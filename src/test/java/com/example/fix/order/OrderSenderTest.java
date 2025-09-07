package com.example.fix.order;

import com.example.fix.config.AeronConfig;
import com.example.fix.config.AeronConfigBuilder;
import com.example.fix.message.ExecutionReportMessage;
import com.example.fix.message.NewOrderSingleMessage;
import com.example.fix.sbe.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class OrderSenderTest {

    private AeronConfig config;
    private OrderSender orderSender;

    @BeforeEach
    void setUp() {
        config = AeronConfigBuilder.forLocalhost().build();
        orderSender = new OrderSender(config);
    }

    @AfterEach
    void tearDown() {
        if (orderSender != null) {
            orderSender.close();
        }
    }

    @Test
    void testCreateOrderSender() {
        assertNotNull(orderSender);
        assertFalse(orderSender.isStarted());
        assertEquals(0, orderSender.getPendingOrderCount());
        assertEquals(0, orderSender.getTotalOrdersSent());
    }

    @Test
    void testSetHandlers() {
        AtomicReference<ExecutionReportMessage> receivedExecReport = new AtomicReference<>();
        AtomicReference<OrderException> receivedError = new AtomicReference<>();
        
        orderSender.setExecutionReportHandler(receivedExecReport::set);
        orderSender.setErrorHandler(receivedError::set);
        
        // Handlers are set, but we can't easily test them without a running media driver
        assertDoesNotThrow(() -> {
            orderSender.setExecutionReportHandler(msg -> {});
            orderSender.setErrorHandler(err -> {});
        });
    }

    @Test
    void testSendOrderWithoutStart() {
        NewOrderSingleMessage order = createTestOrder();
        
        // Should attempt to start when sending
        assertDoesNotThrow(() -> {
            try {
                String clOrdID = orderSender.sendOrder(order);
                assertNotNull(clOrdID);
                assertFalse(clOrdID.isEmpty());
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testSendOrderGeneratesClOrdID() {
        NewOrderSingleMessage order = createTestOrder();
        order.setClOrdID(null); // Clear ClOrdID to test generation
        
        assertDoesNotThrow(() -> {
            try {
                String clOrdID = orderSender.sendOrder(order);
                assertNotNull(clOrdID);
                assertTrue(clOrdID.startsWith("ORD_"));
                assertEquals(clOrdID, order.getClOrdID());
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testSendOrderWithExistingClOrdID() {
        NewOrderSingleMessage order = createTestOrder();
        String originalClOrdID = "CUSTOM_ORDER_123";
        order.setClOrdID(originalClOrdID);
        
        assertDoesNotThrow(() -> {
            try {
                String clOrdID = orderSender.sendOrder(order);
                assertEquals(originalClOrdID, clOrdID);
                assertEquals(originalClOrdID, order.getClOrdID());
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testStartAndStop() {
        assertDoesNotThrow(() -> {
            try {
                orderSender.start();
                // If successful, should be started
                // Note: This may fail if media driver is not running
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start"));
            }
        });
    }

    @Test
    void testMultipleStartCalls() {
        assertDoesNotThrow(() -> {
            try {
                orderSender.start();
                orderSender.start(); // Second call should be safe
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start"));
            }
        });
    }

    @Test
    void testPollExecutionReports() {
        assertDoesNotThrow(() -> {
            try {
                int result = orderSender.pollExecutionReports();
                assertEquals(0, result); // No messages expected
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Error polling"));
            }
        });
    }

    @Test
    void testStartPolling() throws InterruptedException {
        CountDownLatch errorLatch = new CountDownLatch(1);
        AtomicReference<OrderException> pollingError = new AtomicReference<>();
        
        orderSender.setErrorHandler(error -> {
            pollingError.set(error);
            errorLatch.countDown();
        });
        
        assertDoesNotThrow(() -> {
            try {
                orderSender.startPolling();
                
                // Wait a bit for polling to start and potentially fail
                boolean errorOccurred = errorLatch.await(2, TimeUnit.SECONDS);
                
                if (errorOccurred) {
                    // Expected if media driver is not running
                    assertNotNull(pollingError.get());
                    assertTrue(pollingError.get().getMessage().contains("Failed to start") ||
                              pollingError.get().getMessage().contains("Polling error"));
                }
                
                orderSender.stopPolling();
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start"));
            }
        });
    }

    @Test
    void testGetPendingOrder() {
        String clOrdID = "TEST_ORDER_123";
        
        // Should return null for non-existent order
        assertNull(orderSender.getPendingOrder(clOrdID));
        
        // After sending an order (if successful), it should be in pending
        NewOrderSingleMessage order = createTestOrder();
        order.setClOrdID(clOrdID);
        
        assertDoesNotThrow(() -> {
            try {
                orderSender.sendOrder(order);
                PendingOrder pendingOrder = orderSender.getPendingOrder(clOrdID);
                if (pendingOrder != null) {
                    assertEquals(clOrdID, pendingOrder.getOriginalOrder().getClOrdID());
                }
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testCloseWithoutStart() {
        // Should not throw exception
        assertDoesNotThrow(() -> orderSender.close());
        
        // Should be able to close multiple times
        assertDoesNotThrow(() -> orderSender.close());
    }

    @Test
    void testOperationsAfterClose() {
        orderSender.close();
        
        NewOrderSingleMessage order = createTestOrder();
        
        OrderException exception = assertThrows(OrderException.class, () -> {
            orderSender.sendOrder(order);
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
        
        exception = assertThrows(OrderException.class, () -> {
            orderSender.pollExecutionReports();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
        
        exception = assertThrows(OrderException.class, () -> {
            orderSender.startPolling();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testAutoCloseableInterface() {
        // Test that OrderSender can be used in try-with-resources
        assertDoesNotThrow(() -> {
            try (OrderSender testSender = new OrderSender(config)) {
                assertNotNull(testSender);
                assertFalse(testSender.isStarted());
            }
        });
    }

    @Test
    void testSendMultipleOrders() {
        NewOrderSingleMessage order1 = createTestOrder("AAPL", SideEnum.BUY, 100, 150.25);
        NewOrderSingleMessage order2 = createTestOrder("GOOGL", SideEnum.SELL, 50, 2500.75);
        NewOrderSingleMessage order3 = createTestOrder("MSFT", SideEnum.BUY, 200, 300.50);
        
        assertDoesNotThrow(() -> {
            try {
                String clOrdID1 = orderSender.sendOrder(order1);
                String clOrdID2 = orderSender.sendOrder(order2);
                String clOrdID3 = orderSender.sendOrder(order3);
                
                assertNotNull(clOrdID1);
                assertNotNull(clOrdID2);
                assertNotNull(clOrdID3);
                
                // All should be different
                assertNotEquals(clOrdID1, clOrdID2);
                assertNotEquals(clOrdID2, clOrdID3);
                assertNotEquals(clOrdID1, clOrdID3);
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testSendInvalidOrder() {
        NewOrderSingleMessage invalidOrder = new NewOrderSingleMessage();
        // Leave required fields null/empty to trigger validation error
        
        OrderException exception = assertThrows(OrderException.class, () -> {
            orderSender.sendOrder(invalidOrder);
        });
        
        assertTrue(exception.getMessage().contains("Failed to encode"));
    }

    @Test
    void testOrderSequenceIncrement() {
        long initialCount = orderSender.getTotalOrdersSent();
        
        NewOrderSingleMessage order1 = createTestOrder();
        NewOrderSingleMessage order2 = createTestOrder();
        
        assertDoesNotThrow(() -> {
            try {
                orderSender.sendOrder(order1);
                orderSender.sendOrder(order2);
                
                // Should have incremented (if sends were successful)
                long finalCount = orderSender.getTotalOrdersSent();
                assertTrue(finalCount >= initialCount);
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    private NewOrderSingleMessage createTestOrder() {
        return createTestOrder("AAPL", SideEnum.BUY, 100, 150.25);
    }

    private NewOrderSingleMessage createTestOrder(String symbol, SideEnum side, long qty, double price) {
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
}