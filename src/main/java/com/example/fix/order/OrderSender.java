package com.example.fix.order;

import com.example.fix.config.AeronConfig;
import com.example.fix.message.*;
import com.example.fix.transport.AeronPublisher;
import com.example.fix.transport.AeronSubscriber;
import com.example.fix.transport.TransportException;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * OrderSender creates and sends NewOrderSingle messages and handles ExecutionReport responses.
 */
public class OrderSender implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(OrderSender.class);
    
    private final AeronConfig config;
    private final AeronPublisher publisher;
    private final AeronSubscriber subscriber;
    private final NewOrderSingleEncoder orderEncoder;
    private final ExecutionReportDecoder execReportDecoder;
    
    // Order tracking
    private final ConcurrentHashMap<String, PendingOrder> pendingOrders = new ConcurrentHashMap<>();
    private final AtomicLong orderSequence = new AtomicLong(1);
    
    // Event handlers
    private Consumer<ExecutionReportMessage> executionReportHandler;
    private Consumer<OrderException> errorHandler;
    
    private volatile boolean isStarted = false;
    private volatile boolean isShutdown = false;

    public OrderSender(AeronConfig config) {
        this.config = config;
        this.publisher = AeronPublisher.forRequestChannel(config);
        this.subscriber = AeronSubscriber.forResponseChannel(config);
        this.orderEncoder = new NewOrderSingleEncoder();
        this.execReportDecoder = new ExecutionReportDecoder();
        
        // Set up message handler for execution reports
        this.subscriber.setMessageHandler(this::handleIncomingMessage);
        
        logger.info("OrderSender created with config: {}", config);
    }

    /**
     * Sets the handler for execution report messages.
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
     * Starts the OrderSender by connecting to Aeron channels.
     *
     * @throws OrderException if startup fails
     */
    public void start() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderSender has been shutdown");
        }

        if (isStarted) {
            logger.debug("OrderSender already started");
            return;
        }

        try {
            logger.info("Starting OrderSender");
            
            // Connect publisher for sending orders
            publisher.connect();
            logger.debug("Publisher connected");
            
            // Connect subscriber for receiving execution reports
            subscriber.connect();
            logger.debug("Subscriber connected");
            
            isStarted = true;
            logger.info("OrderSender started successfully");
            
        } catch (TransportException e) {
            throw new OrderException("Failed to start OrderSender: " + e.getMessage(), e);
        }
    }

    /**
     * Sends a NewOrderSingle message.
     *
     * @param order the order to send
     * @return the ClOrdID of the sent order
     * @throws OrderException if sending fails
     */
    public String sendOrder(NewOrderSingleMessage order) throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderSender has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        try {
            // Generate ClOrdID if not set
            if (order.getClOrdID() == null || order.getClOrdID().trim().isEmpty()) {
                String clOrdID = generateClOrdID();
                order.setClOrdID(clOrdID);
            }

            // Encode the order
            UnsafeBuffer encodedOrder = orderEncoder.encode(order);
            
            // Track the pending order
            PendingOrder pendingOrder = new PendingOrder(order, System.currentTimeMillis());
            pendingOrders.put(order.getClOrdID(), pendingOrder);
            
            // Send the order
            boolean sent = publisher.publish(encodedOrder);
            
            if (sent) {
                logger.info("Order sent successfully: ClOrdID={}, Symbol={}, Side={}, Qty={}, Price={}", 
                           order.getClOrdID(), order.getSymbol(), order.getSide(), 
                           order.getOrderQty(), order.getPriceAsDecimal());
                
                return order.getClOrdID();
            } else {
                // Remove from pending orders if send failed
                pendingOrders.remove(order.getClOrdID());
                throw new OrderException("Failed to send order: " + order.getClOrdID());
            }
            
        } catch (MessageEncodingException e) {
            throw new OrderException("Failed to encode order: " + e.getMessage(), e);
        } catch (TransportException e) {
            // Remove from pending orders if send failed
            if (order.getClOrdID() != null) {
                pendingOrders.remove(order.getClOrdID());
            }
            throw new OrderException("Transport error sending order: " + e.getMessage(), e);
        }
    }

    /**
     * Polls for incoming execution reports.
     *
     * @return number of messages processed
     * @throws OrderException if polling fails
     */
    public int pollExecutionReports() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderSender has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        try {
            return subscriber.poll();
        } catch (TransportException e) {
            throw new OrderException("Error polling execution reports: " + e.getMessage(), e);
        }
    }

    /**
     * Starts continuous polling for execution reports in a separate thread.
     *
     * @throws OrderException if polling fails to start
     */
    public void startPolling() throws OrderException {
        if (isShutdown) {
            throw new OrderException("OrderSender has been shutdown");
        }

        if (!isStarted) {
            start();
        }

        Thread pollingThread = new Thread(() -> {
            try {
                logger.info("Starting continuous polling for execution reports");
                subscriber.startPolling();
            } catch (TransportException e) {
                logger.error("Error in continuous polling: {}", e.getMessage(), e);
                if (errorHandler != null) {
                    errorHandler.accept(new OrderException("Polling error: " + e.getMessage(), e));
                }
            }
        }, "OrderSender-Polling");
        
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
     * Gets a pending order by ClOrdID.
     *
     * @param clOrdID client order ID
     * @return pending order or null if not found
     */
    public PendingOrder getPendingOrder(String clOrdID) {
        return pendingOrders.get(clOrdID);
    }

    /**
     * Gets the number of pending orders.
     *
     * @return number of pending orders
     */
    public int getPendingOrderCount() {
        return pendingOrders.size();
    }

    /**
     * Gets the total number of orders sent.
     *
     * @return total orders sent
     */
    public long getTotalOrdersSent() {
        return orderSequence.get() - 1;
    }

    /**
     * Checks if the OrderSender is started and ready.
     *
     * @return true if started
     */
    public boolean isStarted() {
        return isStarted && publisher.isConnected() && subscriber.isConnected();
    }

    /**
     * Handles incoming messages from the subscriber.
     */
    private void handleIncomingMessage(AeronSubscriber.MessageData messageData) {
        try {
            // Try to decode as ExecutionReport
            ExecutionReportMessage execReport = execReportDecoder.decode(messageData.getBuffer());
            
            logger.debug("Received ExecutionReport: ClOrdID={}, ExecType={}, OrdStatus={}", 
                        execReport.getClOrdID(), execReport.getExecType(), execReport.getOrdStatus());
            
            // Find matching pending order
            PendingOrder pendingOrder = pendingOrders.get(execReport.getClOrdID());
            
            if (pendingOrder != null) {
                // Update pending order with execution report
                pendingOrder.addExecutionReport(execReport);
                
                // Remove from pending if order is in final state
                if (isFinalState(execReport.getOrdStatus())) {
                    pendingOrders.remove(execReport.getClOrdID());
                    logger.debug("Order completed and removed from pending: ClOrdID={}", execReport.getClOrdID());
                }
                
                // Print execution report details
                printExecutionReport(execReport);
                
                // Call handler if set
                if (executionReportHandler != null) {
                    executionReportHandler.accept(execReport);
                }
                
            } else {
                logger.warn("Received ExecutionReport for unknown order: ClOrdID={}", execReport.getClOrdID());
            }
            
        } catch (MessageDecodingException e) {
            logger.error("Failed to decode execution report: {}", e.getMessage(), e);
            if (errorHandler != null) {
                errorHandler.accept(new OrderException("Failed to decode execution report: " + e.getMessage(), e));
            }
        } catch (Exception e) {
            logger.error("Error processing execution report: {}", e.getMessage(), e);
            if (errorHandler != null) {
                errorHandler.accept(new OrderException("Error processing execution report: " + e.getMessage(), e));
            }
        }
    }

    /**
     * Prints execution report details to console.
     */
    private void printExecutionReport(ExecutionReportMessage execReport) {
        System.out.println("=== EXECUTION REPORT ===");
        System.out.println("ClOrdID: " + execReport.getClOrdID());
        System.out.println("OrderID: " + execReport.getOrderID());
        System.out.println("ExecID: " + execReport.getExecID());
        System.out.println("Symbol: " + execReport.getSymbol());
        System.out.println("Side: " + execReport.getSide());
        System.out.println("ExecType: " + execReport.getExecType());
        System.out.println("OrdStatus: " + execReport.getOrdStatus());
        System.out.println("OrderQty: " + execReport.getOrderQty());
        System.out.println("Price: " + execReport.getPriceAsDecimal());
        System.out.println("LastQty: " + execReport.getLastQty());
        System.out.println("LastPx: " + execReport.getLastPxAsDecimal());
        System.out.println("TransactTime: " + execReport.getTransactTimeAsInstant());
        System.out.println("========================");
    }

    /**
     * Checks if an order status represents a final state.
     */
    private boolean isFinalState(com.example.fix.sbe.OrdStatusEnum ordStatus) {
        return ordStatus == com.example.fix.sbe.OrdStatusEnum.FILLED ||
               ordStatus == com.example.fix.sbe.OrdStatusEnum.CANCELED ||
               ordStatus == com.example.fix.sbe.OrdStatusEnum.REJECTED;
    }

    /**
     * Generates a unique client order ID.
     */
    private String generateClOrdID() {
        return "ORD_" + System.currentTimeMillis() + "_" + orderSequence.getAndIncrement();
    }

    /**
     * Shuts down the OrderSender and releases resources.
     */
    @Override
    public void close() {
        if (isShutdown) {
            return;
        }
        
        logger.info("Shutting down OrderSender");
        isShutdown = true;
        isStarted = false;
        
        // Stop polling
        stopPolling();
        
        // Close transport components
        if (publisher != null) {
            publisher.close();
        }
        
        if (subscriber != null) {
            subscriber.close();
        }
        
        // Clear pending orders
        pendingOrders.clear();
        
        logger.info("OrderSender shutdown complete");
    }
}