package com.example.fix.order;

import com.example.fix.message.ExecutionReportMessage;
import com.example.fix.message.NewOrderSingleMessage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a pending order with its execution reports.
 */
public class PendingOrder {
    private final NewOrderSingleMessage originalOrder;
    private final long sentTimestamp;
    private final List<ExecutionReportMessage> executionReports;
    private volatile ExecutionReportMessage latestExecutionReport;

    public PendingOrder(NewOrderSingleMessage originalOrder, long sentTimestamp) {
        this.originalOrder = originalOrder;
        this.sentTimestamp = sentTimestamp;
        this.executionReports = Collections.synchronizedList(new ArrayList<>());
    }

    /**
     * Adds an execution report to this pending order.
     *
     * @param executionReport the execution report to add
     */
    public void addExecutionReport(ExecutionReportMessage executionReport) {
        executionReports.add(executionReport);
        latestExecutionReport = executionReport;
    }

    /**
     * Gets the original order.
     *
     * @return original NewOrderSingle message
     */
    public NewOrderSingleMessage getOriginalOrder() {
        return originalOrder;
    }

    /**
     * Gets the timestamp when the order was sent.
     *
     * @return sent timestamp in milliseconds
     */
    public long getSentTimestamp() {
        return sentTimestamp;
    }

    /**
     * Gets the sent time as an Instant.
     *
     * @return sent time as Instant
     */
    public Instant getSentTime() {
        return Instant.ofEpochMilli(sentTimestamp);
    }

    /**
     * Gets all execution reports for this order.
     *
     * @return list of execution reports (defensive copy)
     */
    public List<ExecutionReportMessage> getExecutionReports() {
        synchronized (executionReports) {
            return new ArrayList<>(executionReports);
        }
    }

    /**
     * Gets the latest execution report.
     *
     * @return latest execution report or null if none received
     */
    public ExecutionReportMessage getLatestExecutionReport() {
        return latestExecutionReport;
    }

    /**
     * Gets the number of execution reports received.
     *
     * @return number of execution reports
     */
    public int getExecutionReportCount() {
        return executionReports.size();
    }

    /**
     * Checks if this order has received any execution reports.
     *
     * @return true if execution reports have been received
     */
    public boolean hasExecutionReports() {
        return !executionReports.isEmpty();
    }

    /**
     * Gets the current order status from the latest execution report.
     *
     * @return current order status or null if no execution reports
     */
    public com.example.fix.sbe.OrdStatusEnum getCurrentStatus() {
        return latestExecutionReport != null ? latestExecutionReport.getOrdStatus() : null;
    }

    /**
     * Checks if the order is in a final state.
     *
     * @return true if order is filled, canceled, or rejected
     */
    public boolean isInFinalState() {
        com.example.fix.sbe.OrdStatusEnum status = getCurrentStatus();
        return status == com.example.fix.sbe.OrdStatusEnum.FILLED ||
               status == com.example.fix.sbe.OrdStatusEnum.CANCELED ||
               status == com.example.fix.sbe.OrdStatusEnum.REJECTED;
    }

    /**
     * Gets the total filled quantity from all execution reports.
     *
     * @return total filled quantity
     */
    public long getTotalFilledQty() {
        return executionReports.stream()
                .mapToLong(ExecutionReportMessage::getLastQty)
                .sum();
    }

    /**
     * Gets the remaining quantity to be filled.
     *
     * @return remaining quantity
     */
    public long getRemainingQty() {
        return originalOrder.getOrderQty() - getTotalFilledQty();
    }

    /**
     * Calculates the average fill price.
     *
     * @return average fill price or 0.0 if no fills
     */
    public double getAverageFillPrice() {
        List<ExecutionReportMessage> fills = executionReports.stream()
                .filter(er -> er.getLastQty() > 0)
                .toList();
        
        if (fills.isEmpty()) {
            return 0.0;
        }
        
        long totalQty = 0;
        double totalValue = 0.0;
        
        for (ExecutionReportMessage fill : fills) {
            long qty = fill.getLastQty();
            double price = fill.getLastPxAsDecimal();
            totalQty += qty;
            totalValue += qty * price;
        }
        
        return totalQty > 0 ? totalValue / totalQty : 0.0;
    }

    /**
     * Gets the time elapsed since the order was sent.
     *
     * @return elapsed time in milliseconds
     */
    public long getElapsedTime() {
        return System.currentTimeMillis() - sentTimestamp;
    }

    @Override
    public String toString() {
        return "PendingOrder{" +
                "clOrdID='" + originalOrder.getClOrdID() + '\'' +
                ", symbol='" + originalOrder.getSymbol() + '\'' +
                ", side=" + originalOrder.getSide() +
                ", orderQty=" + originalOrder.getOrderQty() +
                ", price=" + originalOrder.getPriceAsDecimal() +
                ", currentStatus=" + getCurrentStatus() +
                ", executionReports=" + executionReports.size() +
                ", elapsedTime=" + getElapsedTime() + "ms" +
                '}';
    }
}