package com.example.fix.app;

import com.example.fix.config.AeronConfig;
import com.example.fix.order.OrderException;
import com.example.fix.order.OrderReceiver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Main application for receiving FIX orders using Aeron transport.
 * Listens for incoming orders and automatically sends execution report acknowledgments.
 */
public class ReceiverApplication {
    private static final Logger logger = LoggerFactory.getLogger(ReceiverApplication.class);
    
    private static final String DEFAULT_PROPERTIES_FILE = "application.properties";
    
    private OrderReceiver orderReceiver;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final CountDownLatch shutdownLatch = new CountDownLatch(1);

    public static void main(String[] args) {
        ReceiverApplication app = new ReceiverApplication();
        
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
        logger.info("Starting FIX Order Receiver Application");
        printBanner();
        
        // Parse command line arguments
        if (args.length > 0 && (args[0].equals("-h") || args[0].equals("--help"))) {
            printUsage();
            return;
        }
        
        // Load configuration
        AeronConfig config = AeronConfig.load(DEFAULT_PROPERTIES_FILE, args);
        logger.info("Loaded configuration: {}", config);
        
        // Initialize OrderReceiver
        orderReceiver = new OrderReceiver(config);
        
        // Set up error handler
        orderReceiver.setErrorHandler(error -> {
            logger.error("Order processing error: {}", error.getMessage(), error);
            System.err.println("ERROR: " + error.getMessage());
        });
        
        // Set up order handler
        orderReceiver.setOrderHandler(order -> {
            logger.info("Order received: ClOrdID={}, Symbol={}, Side={}, Qty={}", 
                       order.getClOrdID(), order.getSymbol(), order.getSide(), order.getOrderQty());
        });
        
        // Set up execution report handler
        orderReceiver.setExecutionReportHandler(execReport -> {
            logger.info("Execution report sent: ClOrdID={}, ExecType={}", 
                       execReport.getClOrdID(), execReport.getExecType());
            System.out.println(">>> Sent acknowledgment for order: " + execReport.getClOrdID());
        });
        
        try {
            // Start the order receiver
            orderReceiver.start();
            logger.info("OrderReceiver started successfully");
            
            // Start polling for orders
            orderReceiver.startPolling();
            logger.info("Started polling for orders");
            
            isRunning.set(true);
            
            // Show status and start interactive mode
            showStatus();
            startInteractiveMode();
            
        } catch (OrderException e) {
            logger.error("Failed to start OrderReceiver: {}", e.getMessage(), e);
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
     * Starts interactive console mode for monitoring and control.
     */
    private void startInteractiveMode() {
        System.out.println("\n=== RECEIVER MONITORING ===");
        System.out.println("The receiver is now listening for incoming orders.");
        System.out.println("Orders will be automatically acknowledged with ExecutionReports.");
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  status - Show application status");
        System.out.println("  stats - Show detailed statistics");
        System.out.println("  help - Show this help");
        System.out.println("  quit - Exit application");
        System.out.println("============================\n");
        
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        
        while (isRunning.get()) {
            try {
                System.out.print("receiver> ");
                String input = reader.readLine();
                
                if (input == null || input.trim().isEmpty()) {
                    continue;
                }
                
                String command = input.trim().toLowerCase();
                
                switch (command) {
                    case "status":
                        showStatus();
                        break;
                    case "stats":
                        showDetailedStats();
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
     * Shows current application status.
     */
    private void showStatus() {
        System.out.println("\n=== APPLICATION STATUS ===");
        System.out.println("Status: " + (isRunning.get() ? "RUNNING" : "STOPPED"));
        System.out.println("OrderReceiver Ready: " + (orderReceiver != null && orderReceiver.isStarted()));
        
        if (orderReceiver != null) {
            System.out.println("Orders Received: " + orderReceiver.getOrdersReceived());
            System.out.println("Execution Reports Sent: " + orderReceiver.getExecutionReportsSent());
        }
        
        System.out.println("===========================\n");
    }

    /**
     * Shows detailed statistics.
     */
    private void showDetailedStats() {
        System.out.println("\n=== DETAILED STATISTICS ===");
        
        if (orderReceiver != null) {
            long ordersReceived = orderReceiver.getOrdersReceived();
            long execReportsSent = orderReceiver.getExecutionReportsSent();
            
            System.out.println("Orders Received: " + ordersReceived);
            System.out.println("Execution Reports Sent: " + execReportsSent);
            System.out.println("Success Rate: " + 
                             (ordersReceived > 0 ? String.format("%.2f%%", (execReportsSent * 100.0 / ordersReceived)) : "N/A"));
            
            System.out.println();
            System.out.println("Connection Status:");
            System.out.println("  Receiver Ready: " + orderReceiver.isStarted());
            
            // Runtime information
            Runtime runtime = Runtime.getRuntime();
            long totalMemory = runtime.totalMemory();
            long freeMemory = runtime.freeMemory();
            long usedMemory = totalMemory - freeMemory;
            
            System.out.println();
            System.out.println("Runtime Information:");
            System.out.println("  Used Memory: " + formatBytes(usedMemory));
            System.out.println("  Free Memory: " + formatBytes(freeMemory));
            System.out.println("  Total Memory: " + formatBytes(totalMemory));
            System.out.println("  Max Memory: " + formatBytes(runtime.maxMemory()));
            
        } else {
            System.out.println("OrderReceiver not initialized");
        }
        
        System.out.println("============================\n");
    }

    /**
     * Formats bytes into human-readable format.
     */
    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    /**
     * Shows help information.
     */
    private void showHelp() {
        System.out.println("\n=== HELP ===");
        System.out.println("Available commands:");
        System.out.println("  status - Show basic application status");
        System.out.println("  stats  - Show detailed statistics and runtime info");
        System.out.println("  help   - Show this help");
        System.out.println("  quit   - Exit application");
        System.out.println();
        System.out.println("Operation:");
        System.out.println("  The receiver automatically listens for NewOrderSingle messages");
        System.out.println("  and responds with ExecutionReport acknowledgments.");
        System.out.println("  All received orders and sent reports are logged.");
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
        System.out.println("║                   FIX Order Receiver                        ║");
        System.out.println("║                  Aeron Transport Layer                       ║");
        System.out.println("║                                                              ║");
        System.out.println("║  High-performance FIX messaging with SBE encoding           ║");
        System.out.println("║  Automatically acknowledges received orders                  ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");
        System.out.println();
    }

    /**
     * Prints usage information.
     */
    private void printUsage() {
        System.out.println("Usage: java -jar receiver-app.jar [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  -h, --help                    Show this help message");
        System.out.println("  --request-channel <channel>   Aeron channel for receiving orders");
        System.out.println("  --response-channel <channel>  Aeron channel for sending execution reports");
        System.out.println("  --request-stream-id <id>      Stream ID for order requests");
        System.out.println("  --response-stream-id <id>     Stream ID for execution report responses");
        System.out.println("  --fragment-limit <limit>      Fragment processing limit per poll");
        System.out.println("  --idle-timeout <ms>           Idle timeout in milliseconds");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java -jar receiver-app.jar");
        System.out.println("  java -jar receiver-app.jar --request-channel \"aeron:udp?endpoint=localhost:40456\"");
        System.out.println();
        System.out.println("The receiver will automatically:");
        System.out.println("  - Listen for incoming NewOrderSingle messages");
        System.out.println("  - Display received order details");
        System.out.println("  - Send ExecutionReport acknowledgments");
        System.out.println("  - Log all activity");
        System.out.println();
    }

    /**
     * Gracefully shuts down the application.
     */
    private void shutdown() {
        if (!isRunning.compareAndSet(true, false)) {
            return; // Already shutting down
        }
        
        logger.info("Shutting down ReceiverApplication");
        
        try {
            if (orderReceiver != null) {
                orderReceiver.close();
                logger.info("OrderReceiver closed");
            }
        } catch (Exception e) {
            logger.error("Error closing OrderReceiver: {}", e.getMessage(), e);
        }
        
        shutdownLatch.countDown();
        logger.info("ReceiverApplication shutdown initiated");
    }
}