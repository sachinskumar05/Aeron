package com.example.fix.app;

import com.example.fix.config.AeronConfig;
import com.example.fix.message.NewOrderSingleMessage;
import com.example.fix.order.OrderException;
import com.example.fix.order.OrderSender;
import com.example.fix.sbe.OrdTypeEnum;
import com.example.fix.sbe.SideEnum;
import com.example.fix.sbe.TimeInForceEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Main application for sending FIX orders using Aeron transport.
 * Provides interactive console interface for sending orders and viewing execution reports.
 */
public class SenderApplication {
    private static final Logger logger = LoggerFactory.getLogger(SenderApplication.class);
    
    private static final String DEFAULT_PROPERTIES_FILE = "application.properties";
    
    private OrderSender orderSender;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final CountDownLatch shutdownLatch = new CountDownLatch(1);

    public static void main(String[] args) {
        SenderApplication app = new SenderApplication();
        
        // Add shutdown hook for graceful cleanup
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutdown signal received");
            app.shutdown();
        }));
        
        try {
            app.run(args);
        } catch (Exception e) {
            logger.error("Application failed: {}", e.getMessage(), e);
            System.err.println("Application failed: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Main application entry point.
     */
    public void run(String[] args) throws Exception {
        logger.info("Starting FIX Order Sender Application");
        printBanner();
        
        // Parse command line arguments
        if (args.length > 0 && (args[0].equals("-h") || args[0].equals("--help"))) {
            printUsage();
            return;
        }
        
        // Load configuration
        AeronConfig config = AeronConfig.load(DEFAULT_PROPERTIES_FILE, args);
        logger.info("Loaded configuration: {}", config);
        
        // Initialize OrderSender
        orderSender = new OrderSender(config);
        
        // Set up error handler
        orderSender.setErrorHandler(error -> {
            logger.error("Order processing error: {}", error.getMessage(), error);
            System.err.println("ERROR: " + error.getMessage());
        });
        
        // Set up execution report handler
        orderSender.setExecutionReportHandler(execReport -> {
            logger.info("Execution report received for order: {}", execReport.getClOrdID());
        });
        
        try {
            // Start the order sender
            orderSender.start();
            logger.info("OrderSender started successfully");
            
            // Start polling for execution reports
            orderSender.startPolling();
            logger.info("Started polling for execution reports");
            
            isRunning.set(true);
            
            // Show status and start interactive mode
            showStatus();
            startInteractiveMode();
            
        } catch (OrderException e) {
            logger.error("Failed to start OrderSender: {}", e.getMessage(), e);
            throw new RuntimeException("Startup failed: " + e.getMessage(), e);
        }
        
        // Wait for shutdown
        try {
            shutdownLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("Interrupted while waiting for shutdown");
        }
        
        logger.info("Application shutdown complete");
    }

    /**
     * Starts interactive console mode for sending orders.
     */
    private void startInteractiveMode() {
        System.out.println("\n=== INTERACTIVE ORDER ENTRY ===");
        System.out.println("Commands:");
        System.out.println("  order - Send a new order");
        System.out.println("  sample - Send sample orders");
        System.out.println("  status - Show application status");
        System.out.println("  help - Show this help");
        System.out.println("  quit - Exit application");
        System.out.println("================================\n");
        
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        
        while (isRunning.get()) {
            try {
                System.out.print("sender> ");
                String input = reader.readLine();
                
                if (input == null || input.trim().isEmpty()) {
                    continue;
                }
                
                String command = input.trim().toLowerCase();
                
                switch (command) {
                    case "order":
                        handleOrderCommand(reader);
                        break;
                    case "sample":
                        handleSampleCommand();
                        break;
                    case "status":
                        showStatus();
                        break;
                    case "help":
                        showHelp();
                        break;
                    case "quit":
                    case "exit":
                        System.out.println("Shutting down...");
                        shutdown();
                        return;
                    default:
                        System.out.println("Unknown command: " + command + ". Type 'help' for available commands.");
                }
                
            } catch (IOException e) {
                logger.error("Error reading input: {}", e.getMessage(), e);
                break;
            } catch (Exception e) {
                logger.error("Error processing command: {}", e.getMessage(), e);
                System.err.println("Error: " + e.getMessage());
            }
        }
    }

    /**
     * Handles the 'order' command for interactive order entry.
     */
    private void handleOrderCommand(BufferedReader reader) throws IOException {
        try {
            System.out.println("\n--- New Order Entry ---");
            
            System.out.print("Symbol: ");
            String symbol = reader.readLine().trim().toUpperCase();
            if (symbol.isEmpty()) {
                System.out.println("Symbol is required");
                return;
            }
            
            System.out.print("Side (BUY/SELL): ");
            String sideStr = reader.readLine().trim().toUpperCase();
            SideEnum side;
            if ("BUY".equals(sideStr) || "B".equals(sideStr)) {
                side = SideEnum.BUY;
            } else if ("SELL".equals(sideStr) || "S".equals(sideStr)) {
                side = SideEnum.SELL;
            } else {
                System.out.println("Invalid side. Use BUY or SELL");
                return;
            }
            
            System.out.print("Quantity: ");
            String qtyStr = reader.readLine().trim();
            long quantity;
            try {
                quantity = Long.parseLong(qtyStr);
                if (quantity <= 0) {
                    System.out.println("Quantity must be positive");
                    return;
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid quantity format");
                return;
            }
            
            System.out.print("Price: ");
            String priceStr = reader.readLine().trim();
            double price;
            try {
                price = Double.parseDouble(priceStr);
                if (price < 0) {
                    System.out.println("Price cannot be negative");
                    return;
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid price format");
                return;
            }
            
            // Create and send order
            NewOrderSingleMessage order = new NewOrderSingleMessage();
            order.setSymbol(symbol);
            order.setSide(side);
            order.setOrderQty(quantity);
            order.setPriceFromDecimal(price);
            order.setOrdType(OrdTypeEnum.LIMIT);
            order.setTimeInForce(TimeInForceEnum.DAY);
            order.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
            
            String clOrdID = orderSender.sendOrder(order);
            System.out.println("Order sent successfully! ClOrdID: " + clOrdID);
            
        } catch (OrderException e) {
            System.err.println("Failed to send order: " + e.getMessage());
            logger.error("Failed to send order: {}", e.getMessage(), e);
        }
    }

    /**
     * Handles the 'sample' command to send predefined sample orders.
     */
    private void handleSampleCommand() {
        System.out.println("\n--- Sending Sample Orders ---");
        
        NewOrderSingleMessage[] sampleOrders = {
            createSampleOrder("AAPL", SideEnum.BUY, 100, 150.25),
            createSampleOrder("MSFT", SideEnum.SELL, 50, 300.50),
            createSampleOrder("GOOGL", SideEnum.BUY, 25, 2500.75),
            createSampleOrder("TSLA", SideEnum.SELL, 75, 800.00)
        };
        
        for (NewOrderSingleMessage order : sampleOrders) {
            try {
                String clOrdID = orderSender.sendOrder(order);
                System.out.println("Sample order sent: " + order.getSymbol() + " " + 
                                 order.getSide() + " " + order.getOrderQty() + 
                                 " @ " + order.getPriceAsDecimal() + " (ClOrdID: " + clOrdID + ")");
                
                // Small delay between orders
                Thread.sleep(100);
                
            } catch (OrderException e) {
                System.err.println("Failed to send sample order: " + e.getMessage());
                logger.error("Failed to send sample order: {}", e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        System.out.println("Sample orders completed");
    }

    /**
     * Creates a sample order with the given parameters.
     */
    private NewOrderSingleMessage createSampleOrder(String symbol, SideEnum side, long qty, double price) {
        NewOrderSingleMessage order = new NewOrderSingleMessage();
        order.setSymbol(symbol);
        order.setSide(side);
        order.setOrderQty(qty);
        order.setPriceFromDecimal(price);
        order.setOrdType(OrdTypeEnum.LIMIT);
        order.setTimeInForce(TimeInForceEnum.DAY);
        order.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
        return order;
    }

    /**
     * Shows current application status.
     */
    private void showStatus() {
        System.out.println("\n=== APPLICATION STATUS ===");
        System.out.println("Status: " + (isRunning.get() ? "RUNNING" : "STOPPED"));
        System.out.println("OrderSender Ready: " + (orderSender != null && orderSender.isStarted()));
        
        if (orderSender != null) {
            System.out.println("Total Orders Sent: " + orderSender.getTotalOrdersSent());
            System.out.println("Pending Orders: " + orderSender.getPendingOrderCount());
        }
        
        System.out.println("==========================\n");
    }

    /**
     * Shows help information.
     */
    private void showHelp() {
        System.out.println("\n=== HELP ===");
        System.out.println("Available commands:");
        System.out.println("  order  - Interactive order entry");
        System.out.println("  sample - Send predefined sample orders");
        System.out.println("  status - Show application status");
        System.out.println("  help   - Show this help");
        System.out.println("  quit   - Exit application");
        System.out.println();
        System.out.println("Configuration:");
        System.out.println("  Use command line arguments to override configuration:");
        System.out.println("  --request-channel <channel>");
        System.out.println("  --response-channel <channel>");
        System.out.println("  --request-stream-id <id>");
        System.out.println("  --response-stream-id <id>");
        System.out.println("=============\n");
    }

    /**
     * Prints application banner.
     */
    private void printBanner() {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║                    FIX Order Sender                         ║");
        System.out.println("║                  Aeron Transport Layer                       ║");
        System.out.println("║                                                              ║");
        System.out.println("║  High-performance FIX messaging with SBE encoding           ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");
        System.out.println();
    }

    /**
     * Prints usage information.
     */
    private void printUsage() {
        System.out.println("Usage: java -jar sender-app.jar [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  -h, --help                    Show this help message");
        System.out.println("  --request-channel <channel>   Aeron channel for sending orders");
        System.out.println("  --response-channel <channel>  Aeron channel for receiving execution reports");
        System.out.println("  --request-stream-id <id>      Stream ID for order requests");
        System.out.println("  --response-stream-id <id>     Stream ID for execution report responses");
        System.out.println("  --fragment-limit <limit>      Fragment processing limit per poll");
        System.out.println("  --idle-timeout <ms>           Idle timeout in milliseconds");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java -jar sender-app.jar");
        System.out.println("  java -jar sender-app.jar --request-channel \"aeron:udp?endpoint=localhost:40456\"");
        System.out.println();
    }

    /**
     * Gracefully shuts down the application.
     */
    private void shutdown() {
        if (!isRunning.compareAndSet(true, false)) {
            return; // Already shutting down
        }
        
        logger.info("Shutting down SenderApplication");
        
        try {
            if (orderSender != null) {
                orderSender.close();
                logger.info("OrderSender closed");
            }
        } catch (Exception e) {
            logger.error("Error closing OrderSender: {}", e.getMessage(), e);
        }
        
        shutdownLatch.countDown();
        logger.info("SenderApplication shutdown initiated");
    }
}