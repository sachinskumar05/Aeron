package com.example.fix.order;

import com.example.fix.message.ExecutionReportMessage;
import com.example.fix.message.NewOrderSingleMessage;
import com.example.fix.sbe.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PendingOrderTest {

    private NewOrderSingleMessage originalOrder;
    private PendingOrder pendingOrder;
    private long sentTimestamp;

    @BeforeEach
    void setUp() {
        originalOrder = new NewOrderSingleMessage();
        originalOrder.setClOrdID("TEST123");
        originalOrder.setSymbol("AAPL");
        originalOrder.setSide(SideEnum.BUY);
        originalOrder.setOrderQty(100);
        originalOrder.setPriceFromDecimal(150.25);
        originalOrder.setOrdType(OrdTypeEnum.LIMIT);
        originalOrder.setTimeInForce(TimeInForceEnum.DAY);
        originalOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        sentTimestamp = System.currentTimeMillis();
        pendingOrder = new PendingOrder(originalOrder, sentTimestamp);
    }

    @Test
    void testInitialState() {
        assertEquals(originalOrder, pendingOrder.getOriginalOrder());
        assertEquals(sentTimestamp, pendingOrder.getSentTimestamp());
        assertEquals(0, pendingOrder.getExecutionReportCount());
        assertFalse(pendingOrder.hasExecutionReports());
        assertNull(pendingOrder.getLatestExecutionReport());
        assertNull(pendingOrder.getCurrentStatus());
        assertFalse(pendingOrder.isInFinalState());
        assertEquals(0, pendingOrder.getTotalFilledQty());
        assertEquals(100, pendingOrder.getRemainingQty());
        assertEquals(0.0, pendingOrder.getAverageFillPrice(), 0.01);
    }

    @Test
    void testSentTime() {
        Instant sentTime = pendingOrder.getSentTime();
        assertEquals(sentTimestamp, sentTime.toEpochMilli());
    }

    @Test
    void testAddExecutionReport() {
        ExecutionReportMessage execReport = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        
        pendingOrder.addExecutionReport(execReport);
        
        assertEquals(1, pendingOrder.getExecutionReportCount());
        assertTrue(pendingOrder.hasExecutionReports());
        assertEquals(execReport, pendingOrder.getLatestExecutionReport());
        assertEquals(OrdStatusEnum.NEW, pendingOrder.getCurrentStatus());
        assertFalse(pendingOrder.isInFinalState());
    }

    @Test
    void testMultipleExecutionReports() {
        ExecutionReportMessage ack = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        ExecutionReportMessage partialFill = createExecutionReport(ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED, 50, 150.30);
        ExecutionReportMessage fill = createExecutionReport(ExecTypeEnum.FILL, OrdStatusEnum.FILLED, 50, 150.35);
        
        pendingOrder.addExecutionReport(ack);
        pendingOrder.addExecutionReport(partialFill);
        pendingOrder.addExecutionReport(fill);
        
        assertEquals(3, pendingOrder.getExecutionReportCount());
        assertEquals(fill, pendingOrder.getLatestExecutionReport());
        assertEquals(OrdStatusEnum.FILLED, pendingOrder.getCurrentStatus());
        assertTrue(pendingOrder.isInFinalState());
        
        List<ExecutionReportMessage> reports = pendingOrder.getExecutionReports();
        assertEquals(3, reports.size());
        assertEquals(ack, reports.get(0));
        assertEquals(partialFill, reports.get(1));
        assertEquals(fill, reports.get(2));
    }

    @Test
    void testTotalFilledQty() {
        ExecutionReportMessage ack = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        ExecutionReportMessage partialFill1 = createExecutionReport(ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED, 30, 150.25);
        ExecutionReportMessage partialFill2 = createExecutionReport(ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED, 40, 150.30);
        ExecutionReportMessage fill = createExecutionReport(ExecTypeEnum.FILL, OrdStatusEnum.FILLED, 30, 150.35);
        
        pendingOrder.addExecutionReport(ack);
        assertEquals(0, pendingOrder.getTotalFilledQty());
        assertEquals(100, pendingOrder.getRemainingQty());
        
        pendingOrder.addExecutionReport(partialFill1);
        assertEquals(30, pendingOrder.getTotalFilledQty());
        assertEquals(70, pendingOrder.getRemainingQty());
        
        pendingOrder.addExecutionReport(partialFill2);
        assertEquals(70, pendingOrder.getTotalFilledQty());
        assertEquals(30, pendingOrder.getRemainingQty());
        
        pendingOrder.addExecutionReport(fill);
        assertEquals(100, pendingOrder.getTotalFilledQty());
        assertEquals(0, pendingOrder.getRemainingQty());
    }

    @Test
    void testAverageFillPrice() {
        ExecutionReportMessage ack = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        ExecutionReportMessage fill1 = createExecutionReport(ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED, 40, 150.00);
        ExecutionReportMessage fill2 = createExecutionReport(ExecTypeEnum.FILL, OrdStatusEnum.FILLED, 60, 151.00);
        
        pendingOrder.addExecutionReport(ack);
        assertEquals(0.0, pendingOrder.getAverageFillPrice(), 0.01);
        
        pendingOrder.addExecutionReport(fill1);
        assertEquals(150.00, pendingOrder.getAverageFillPrice(), 0.01);
        
        pendingOrder.addExecutionReport(fill2);
        // Average: (40 * 150.00 + 60 * 151.00) / 100 = 150.60
        assertEquals(150.60, pendingOrder.getAverageFillPrice(), 0.01);
    }

    @Test
    void testFinalStates() {
        // Test FILLED state
        ExecutionReportMessage filled = createExecutionReport(ExecTypeEnum.FILL, OrdStatusEnum.FILLED, 100, 150.25);
        pendingOrder.addExecutionReport(filled);
        assertTrue(pendingOrder.isInFinalState());
        
        // Test CANCELED state
        pendingOrder = new PendingOrder(originalOrder, sentTimestamp);
        ExecutionReportMessage canceled = createExecutionReport(ExecTypeEnum.CANCELED, OrdStatusEnum.CANCELED, 0, 0.0);
        pendingOrder.addExecutionReport(canceled);
        assertTrue(pendingOrder.isInFinalState());
        
        // Test REJECTED state
        pendingOrder = new PendingOrder(originalOrder, sentTimestamp);
        ExecutionReportMessage rejected = createExecutionReport(ExecTypeEnum.REJECTED, OrdStatusEnum.REJECTED, 0, 0.0);
        pendingOrder.addExecutionReport(rejected);
        assertTrue(pendingOrder.isInFinalState());
        
        // Test non-final states
        pendingOrder = new PendingOrder(originalOrder, sentTimestamp);
        ExecutionReportMessage newOrder = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        pendingOrder.addExecutionReport(newOrder);
        assertFalse(pendingOrder.isInFinalState());
        
        ExecutionReportMessage partialFill = createExecutionReport(ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED, 50, 150.25);
        pendingOrder.addExecutionReport(partialFill);
        assertFalse(pendingOrder.isInFinalState());
    }

    @Test
    void testElapsedTime() throws InterruptedException {
        long initialElapsed = pendingOrder.getElapsedTime();
        assertTrue(initialElapsed >= 0);
        
        Thread.sleep(10); // Wait a bit
        
        long laterElapsed = pendingOrder.getElapsedTime();
        assertTrue(laterElapsed > initialElapsed);
    }

    @Test
    void testGetExecutionReportsDefensiveCopy() {
        ExecutionReportMessage execReport1 = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        ExecutionReportMessage execReport2 = createExecutionReport(ExecTypeEnum.FILL, OrdStatusEnum.FILLED, 100, 150.25);
        
        pendingOrder.addExecutionReport(execReport1);
        
        List<ExecutionReportMessage> reports1 = pendingOrder.getExecutionReports();
        assertEquals(1, reports1.size());
        
        pendingOrder.addExecutionReport(execReport2);
        
        // Original list should not be modified
        assertEquals(1, reports1.size());
        
        List<ExecutionReportMessage> reports2 = pendingOrder.getExecutionReports();
        assertEquals(2, reports2.size());
        
        // Modifying returned list should not affect internal state
        reports2.clear();
        assertEquals(2, pendingOrder.getExecutionReportCount());
    }

    @Test
    void testToString() {
        ExecutionReportMessage execReport = createExecutionReport(ExecTypeEnum.NEW, OrdStatusEnum.NEW, 0, 0.0);
        pendingOrder.addExecutionReport(execReport);
        
        String toString = pendingOrder.toString();
        
        assertTrue(toString.contains("PendingOrder"));
        assertTrue(toString.contains("clOrdID='TEST123'"));
        assertTrue(toString.contains("symbol='AAPL'"));
        assertTrue(toString.contains("side=BUY"));
        assertTrue(toString.contains("orderQty=100"));
        assertTrue(toString.contains("price=150.25"));
        assertTrue(toString.contains("currentStatus=NEW"));
        assertTrue(toString.contains("executionReports=1"));
        assertTrue(toString.contains("elapsedTime="));
    }

    @Test
    void testConcurrentAccess() throws InterruptedException {
        // Test thread safety of execution report list
        int numThreads = 10;
        int reportsPerThread = 10;
        Thread[] threads = new Thread[numThreads];
        
        for (int i = 0; i < numThreads; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < reportsPerThread; j++) {
                    ExecutionReportMessage report = createExecutionReport(
                        ExecTypeEnum.PARTIAL_FILL, 
                        OrdStatusEnum.PARTIALLY_FILLED, 
                        1, 
                        150.0 + threadId + j * 0.01
                    );
                    pendingOrder.addExecutionReport(report);
                }
            });
        }
        
        // Start all threads
        for (Thread thread : threads) {
            thread.start();
        }
        
        // Wait for all threads to complete
        for (Thread thread : threads) {
            thread.join();
        }
        
        // Verify all reports were added
        assertEquals(numThreads * reportsPerThread, pendingOrder.getExecutionReportCount());
        assertEquals(numThreads * reportsPerThread, pendingOrder.getTotalFilledQty());
    }

    private ExecutionReportMessage createExecutionReport(ExecTypeEnum execType, OrdStatusEnum ordStatus, 
                                                        long lastQty, double lastPx) {
        ExecutionReportMessage execReport = new ExecutionReportMessage();
        execReport.setOrderID("ORD123");
        execReport.setClOrdID("TEST123");
        execReport.setExecID("EXEC" + System.nanoTime());
        execReport.setExecType(execType);
        execReport.setOrdStatus(ordStatus);
        execReport.setSymbol("AAPL");
        execReport.setSide(SideEnum.BUY);
        execReport.setOrderQty(100);
        execReport.setPriceFromDecimal(150.25);
        execReport.setLastQty(lastQty);
        execReport.setLastPxFromDecimal(lastPx);
        execReport.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
        return execReport;
    }
}