package com.example.fix.order;

import com.example.fix.config.AeronConfig;
import com.example.fix.message.*;
import com.example.fix.transport.AeronPublisher;
import com.example.fix.transport.AeronSubscriber;
import com.example.fix.transport.TransportException;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * OrderReceiver subscribes to NewOrderSingle messages and sends ExecutionReport responses.
 */
public class OrderReceiver implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(OrderReceiver.class);
    
    private final AeronConfig config;
    private final AeronSubscriber subscriber;
    private final AeronPublisher publisher;
    private final NewOrderSingleDecoder orderDecoder;
    private final ExecutionReportEncoder execReportEncoder;
    
    // Statistics
    private final AtomicLong ordersReceived = new AtomicLong(0);
    private final AtomicLong executionReportsSent = new AtomicLong(0);
    
    // Event handlers
    private Consumer<NewOrderSingleMessage> orderHandler;
    private Consumer<ExecutionReportMessage> executionReportHandler;
    private Consumer<OrderException> errorHandler;
    
    private volatile boolean isStarted = false;
    private volatile boolean isShutdown = false;

    public OrderReceiver(AeronConfig config) {
        this.config = config;
        this.subscriber = AeronSubscriber.forRequestChannel(config);
        this.publisher = AeronPublisher.forResponseChannel(config);
        this.orderDecoder = new NewOrderSingleDecoder();
        this.execReportEncoder = new ExecutionReportEncoder();
        
        // Set up message handler for incoming orders
        this.subscriber.setMessageHandler(this::handleIncomingMessage);
        
        logger.info("OrderReceiver created with config: {}", config);
    }

    /**
     * Sets the handler for received NewOrderSingle messages.
     *
     * @param handler order handler
     */
    public void setOrderHandler(Consumer<NewOrderSingleMessage> handler) {
        this.orderHandler = handler;
    }

    /**
     * Sets the handler for sent ExecutionReport messages.
     *
     * @param handler execution report handler
     */
    public void setExecutionReportHandler(Consumer<ExecutionReportMessage> handler) {
        this.executionReportHandler = handler;
    }

    /**
     * Sets the error handler for order processing errors.
     *
     * @param handler error handler
     */
    public void setErrorHandler(Consumer<OrderException> handler) {
        this.errorHandler = handler;
    }

    /**
     * Starts the OrderReceiver by connecting to Aeron channels.
     *
     * @throws OrderException if startup fails
     */
    public void start() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderReceiver has been shutdown");
        }

        if (isStarted) {
            logger.debug("OrderReceiver already started");
            return;
        }

        try {
            logger.info("Starting OrderReceiver");
            
            // Connect subscriber for receiving orders
            subscriber.connect();
            logger.debug("Subscriber connected");
            
            // Connect publisher for sending execution reports
            publisher.connect();
            logger.debug("Publisher connected");
            
            isStarted = true;
            logger.info("OrderReceiver started successfully");
            
        } catch (TransportException e) {
            throw new OrderException("Failed to start OrderReceiver: " + e.getMessage(), e);
        }
    }

    /**
     * Polls for incoming NewOrderSingle messages.
     *
     * @return number of messages processed
     * @throws OrderException if polling fails
     */
    public int pollOrders() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderReceiver has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        try {
            return subscriber.poll();
        } catch (TransportException e) {
            throw new OrderException("Error polling orders: " + e.getMessage(), e);
        }
    }

    /**
     * Starts continuous polling for orders in a separate thread.
     *
     * @throws OrderException if polling fails to start
     */
    public void startPolling() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderReceiver has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        Thread pollingThread = new Thread(() -> {
            try {
                logger.info("Starting continuous polling for orders");
                subscriber.startPolling();
            } catch (TransportException e) {
                logger.error("Error in continuous polling: {}", e.getMessage(), e);
                if (errorHandler != null) {
                    errorHandler.accept(new OrderException("Polling error: " + e.getMessage(), e));
                }
            }
        }, "OrderReceiver-Polling");
        
        pollingThread.setDaemon(true);
        pollingThread.start();
    }

    /**
     * Stops continuous polling.
     */
    public void stopPolling() {
        subscriber.stopPolling();
    }

    /**
     * Sends an ExecutionReport message.
     *
     * @param executionReport the execution report to send
     * @throws OrderException if sending fails
     */
    public void sendExecutionReport(ExecutionReportMessage executionReport) throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderReceiver has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        try {
            // Encode the execution report
            UnsafeBuffer encodedReport = execReportEncoder.encode(executionReport);
            
            // Send the execution report
            boolean sent = publisher.publish(encodedReport);
            
            if (sent) {
                executionReportsSent.incrementAndGet();
                
                logger.info("ExecutionReport sent: ClOrdID={}, ExecType={}, OrdStatus={}", 
                           executionReport.getClOrdID(), executionReport.getExecType(), executionReport.getOrdStatus());
                
                // Call handler if set
                if (executionReportHandler != null) {
                    executionReportHandler.accept(executionReport);
                }
                
            } else {
                throw new OrderException("Failed to send ExecutionReport: " + executionReport.getClOrdID());
            }
            
        } catch (MessageEncodingException e) {
            throw new OrderException("Failed to encode ExecutionReport: " + e.getMessage(), e);
        } catch (TransportException e) {
            throw new OrderException("Transport error sending ExecutionReport: " + e.getMessage(), e);
        }
    }

    /**
     * Processes a received NewOrderSingle and sends an acknowledgment.
     *
     * @param order the received order
     * @throws OrderException if processing fails
     */
    public void processOrder(NewOrderSingleMessage order) throws OrderException {
        try {
            logger.debug("Processing order: ClOrdID={}, Symbol={}, Side={}, Qty={}", 
                        order.getClOrdID(), order.getSymbol(), order.getSide(), order.getOrderQty());
            
            // Print order details to console
            printOrderDetails(order);
            
            // Create acknowledgment ExecutionReport
            ExecutionReportMessage acknowledgment = ExecutionReportMessage.createAcknowledgment(order);
            
            // Send the acknowledgment
            sendExecutionReport(acknowledgment);
            
            logger.debug("Order processed and acknowledged: ClOrdID={}", order.getClOrdID());
            
        } catch (Exception e) {
            throw new OrderException("Failed to process order: " + e.getMessage(), e);
        }
    }

    /**
     * Gets the number of orders received.
     *
     * @return orders received count
     */
    public long getOrdersReceived() {
        return ordersReceived.get();
    }

    /**
     * Gets the number of execution reports sent.
     *
     * @return execution reports sent count
     */
    public long getExecutionReportsSent() {
        return executionReportsSent.get();
    }

    /**
     * Checks if the OrderReceiver is started and ready.
     *
     * @return true if started
     */
    public boolean isStarted() {
        return isStarted && subscriber.isConnected() && publisher.isConnected();
    }

    /**
     * Handles incoming messages from the subscriber.
     */
    private void handleIncomingMessage(AeronSubscriber.MessageData messageData) {
        try {
            // Try to decode as NewOrderSingle
            NewOrderSingleMessage order = orderDecoder.decode(messageData.getBuffer());
            
            ordersReceived.incrementAndGet();
            
            logger.debug("Received NewOrderSingle: ClOrdID={}, Symbol={}, Side={}, Qty={}", 
                        order.getClOrdID(), order.getSymbol(), order.getSide(), order.getOrderQty());
            
            // Call order handler if set
            if (orderHandler != null) {
                orderHandler.accept(order);
            }
            
            // Process the order (send acknowledgment)
            processOrder(order);
            
        } catch (MessageDecodingException e) {
            logger.error("Failed to decode NewOrderSingle: {}", e.getMessage(), e);
            if (errorHandler != null) {
                errorHandler.accept(new OrderException("Failed to decode order: " + e.getMessage(), e));
            }
        } catch (OrderException e) {
            logger.error("Failed to process order: {}", e.getMessage(), e);
            if (errorHandler != null) {
                errorHandler.accept(e);
            }
        } catch (Exception e) {
            logger.error("Unexpected error processing order: {}", e.getMessage(), e);
            if (errorHandler != null) {
                errorHandler.accept(new OrderException("Unexpected error: " + e.getMessage(), e));
            }
        }
    }

    /**
     * Prints order details to console.
     */
    private void printOrderDetails(NewOrderSingleMessage order) {
        System.out.println("=== NEW ORDER SINGLE ===");
        System.out.println("ClOrdID: " + order.getClOrdID());
        System.out.println("Symbol: " + order.getSymbol());
        System.out.println("Side: " + order.getSide());
        System.out.println("OrderQty: " + order.getOrderQty());
        System.out.println("Price: " + order.getPriceAsDecimal());
        System.out.println("OrdType: " + order.getOrdType());
        System.out.println("TimeInForce: " + order.getTimeInForce());
        System.out.println("TransactTime: " + order.getTransactTimeAsInstant());
        System.out.println("========================");
    }

    /**
     * Shuts down the OrderReceiver and releases resources.
     */
    @Override
    public void close() {
        if (isShutdown) {
            return;
        }
        
        logger.info("Shutting down OrderReceiver");
        isShutdown = true;
        isStarted = false;
        
        // Stop polling
        stopPolling();
        
        // Close transport components
        if (subscriber != null) {
            subscriber.close();
        }
        
        if (publisher != null) {
            publisher.close();
        }
        
        logger.info("OrderReceiver shutdown complete");
    }
}