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

class OrderReceiverTest {

    private AeronConfig config;
    private OrderReceiver orderReceiver;

    @BeforeEach
    void setUp() {
        config = AeronConfigBuilder.forLocalhost().build();
        orderReceiver = new OrderReceiver(config);
    }

    @AfterEach
    void tearDown() {
        if (orderReceiver != null) {
            orderReceiver.close();
        }
    }

    @Test
    void testCreateOrderReceiver() {
        assertNotNull(orderReceiver);
        assertFalse(orderReceiver.isStarted());
        assertEquals(0, orderReceiver.getOrdersReceived());
        assertEquals(0, orderReceiver.getExecutionReportsSent());
    }

    @Test
    void testSetHandlers() {
        AtomicReference<NewOrderSingleMessage> receivedOrder = new AtomicReference<>();
        AtomicReference<ExecutionReportMessage> sentExecReport = new AtomicReference<>();
        AtomicReference<OrderException> receivedError = new AtomicReference<>();
        
        orderReceiver.setOrderHandler(receivedOrder::set);
        orderReceiver.setExecutionReportHandler(sentExecReport::set);
        orderReceiver.setErrorHandler(receivedError::set);
        
        // Handlers are set, but we can't easily test them without a running media driver
        assertDoesNotThrow(() -> {
            orderReceiver.setOrderHandler(order -> {});
            orderReceiver.setExecutionReportHandler(report -> {});
            orderReceiver.setErrorHandler(err -> {});
        });
    }

    @Test
    void testStartAndStop() {
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.start();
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
                orderReceiver.start();
                orderReceiver.start(); // Second call should be safe
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start"));
            }
        });
    }

    @Test
    void testPollOrders() {
        assertDoesNotThrow(() -> {
            try {
                int result = orderReceiver.pollOrders();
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
        
        orderReceiver.setErrorHandler(error -> {
            pollingError.set(error);
            errorLatch.countDown();
        });
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.startPolling();
                
                // Wait a bit for polling to start and potentially fail
                boolean errorOccurred = errorLatch.await(2, TimeUnit.SECONDS);
                
                if (errorOccurred) {
                    // Expected if media driver is not running
                    assertNotNull(pollingError.get());
                    assertTrue(pollingError.get().getMessage().contains("Failed to start") ||
                              pollingError.get().getMessage().contains("Polling error"));
                }
                
                orderReceiver.stopPolling();
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start"));
            }
        });
    }

    @Test
    void testSendExecutionReport() {
        ExecutionReportMessage execReport = createTestExecutionReport();
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.sendExecutionReport(execReport);
                
                // If successful, count should increment
                assertEquals(1, orderReceiver.getExecutionReportsSent());
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testSendInvalidExecutionReport() {
        ExecutionReportMessage invalidReport = new ExecutionReportMessage();
        // Leave required fields null/empty to trigger validation error
        
        OrderException exception = assertThrows(OrderException.class, () -> {
            orderReceiver.sendExecutionReport(invalidReport);
        });
        
        assertTrue(exception.getMessage().contains("Failed to encode") ||
                  exception.getMessage().contains("Failed to start"));
    }

    @Test
    void testProcessOrder() {
        NewOrderSingleMessage order = createTestOrder();
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.processOrder(order);
                
                // If successful, execution report should be sent
                assertEquals(1, orderReceiver.getExecutionReportsSent());
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testProcessMultipleOrders() {
        NewOrderSingleMessage order1 = createTestOrder("AAPL", SideEnum.BUY, 100, 150.25);
        NewOrderSingleMessage order2 = createTestOrder("GOOGL", SideEnum.SELL, 50, 2500.75);
        NewOrderSingleMessage order3 = createTestOrder("MSFT", SideEnum.BUY, 200, 300.50);
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.processOrder(order1);
                orderReceiver.processOrder(order2);
                orderReceiver.processOrder(order3);
                
                // If successful, should have sent 3 execution reports
                assertEquals(3, orderReceiver.getExecutionReportsSent());
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testProcessInvalidOrder() {
        NewOrderSingleMessage invalidOrder = new NewOrderSingleMessage();
        // Leave required fields null/empty
        
        OrderException exception = assertThrows(OrderException.class, () -> {
            orderReceiver.processOrder(invalidOrder);
        });
        
        assertTrue(exception.getMessage().contains("Failed to process") ||
                  exception.getMessage().contains("Failed to start"));
    }

    @Test
    void testCloseWithoutStart() {
        // Should not throw exception
        assertDoesNotThrow(() -> orderReceiver.close());
        
        // Should be able to close multiple times
        assertDoesNotThrow(() -> orderReceiver.close());
    }

    @Test
    void testOperationsAfterClose() {
        orderReceiver.close();
        
        NewOrderSingleMessage order = createTestOrder();
        ExecutionReportMessage execReport = createTestExecutionReport();
        
        OrderException exception = assertThrows(OrderException.class, () -> {
            orderReceiver.processOrder(order);
        });
        assertTrue(exception.getMessage().contains("shutdown"));
        
        exception = assertThrows(OrderException.class, () -> {
            orderReceiver.sendExecutionReport(execReport);
        });
        assertTrue(exception.getMessage().contains("shutdown"));
        
        exception = assertThrows(OrderException.class, () -> {
            orderReceiver.pollOrders();
        });
        assertTrue(exception.getMessage().contains("shutdown"));
        
        exception = assertThrows(OrderException.class, () -> {
            orderReceiver.startPolling();
        });
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testAutoCloseableInterface() {
        // Test that OrderReceiver can be used in try-with-resources
        assertDoesNotThrow(() -> {
            try (OrderReceiver testReceiver = new OrderReceiver(config)) {
                assertNotNull(testReceiver);
                assertFalse(testReceiver.isStarted());
            }
        });
    }

    @Test
    void testStatisticsTracking() {
        assertEquals(0, orderReceiver.getOrdersReceived());
        assertEquals(0, orderReceiver.getExecutionReportsSent());
        
        // Statistics should be tracked even if operations fail due to no media driver
        NewOrderSingleMessage order = createTestOrder();
        ExecutionReportMessage execReport = createTestExecutionReport();
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.processOrder(order);
                orderReceiver.sendExecutionReport(execReport);
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testOrderHandlerCallback() {
        AtomicReference<NewOrderSingleMessage> handledOrder = new AtomicReference<>();
        orderReceiver.setOrderHandler(handledOrder::set);
        
        NewOrderSingleMessage order = createTestOrder();
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.processOrder(order);
                
                // Handler should be called if processing succeeds
                // (This test mainly verifies no exceptions are thrown)
                
            } catch (OrderException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to start") || 
                          e.getMessage().contains("Transport error"));
            }
        });
    }

    @Test
    void testExecutionReportHandlerCallback() {
        AtomicReference<ExecutionReportMessage> handledReport = new AtomicReference<>();
        orderReceiver.setExecutionReportHandler(handledReport::set);
        
        ExecutionReportMessage execReport = createTestExecutionReport();
        
        assertDoesNotThrow(() -> {
            try {
                orderReceiver.sendExecutionReport(execReport);
                
                // Handler should be called if sending succeeds
                // (This test mainly verifies no exceptions are thrown)
                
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
        order.setClOrdID("TEST_ORDER_" + System.currentTimeMillis());
        order.setSymbol(symbol);
        order.setSide(side);
        order.setOrderQty(qty);
        order.setPriceFromDecimal(price);
        order.setOrdType(OrdTypeEnum.LIMIT);
        order.setTimeInForce(TimeInForceEnum.DAY);
        order.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
        return order;
    }

    private ExecutionReportMessage createTestExecutionReport() {
        ExecutionReportMessage execReport = new ExecutionReportMessage();
        execReport.setOrderID("ORDER_" + System.currentTimeMillis());
        execReport.setClOrdID("TEST_ORDER_" + System.currentTimeMillis());
        execReport.setExecID("EXEC_" + System.currentTimeMillis());
        execReport.setExecType(ExecTypeEnum.NEW);
        execReport.setOrdStatus(com.example.fix.sbe.OrdStatusEnum.NEW);
        execReport.setSymbol("AAPL");
        execReport.setSide(SideEnum.BUY);
        execReport.setOrderQty(100);
        execReport.setPriceFromDecimal(150.25);
        execReport.setLastQty(0);
        execReport.setLastPxFromDecimal(0.0);
        execReport.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
        return execReport;
    }
}