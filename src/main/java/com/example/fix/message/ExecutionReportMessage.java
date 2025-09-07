package com.example.fix.message;

import com.example.fix.sbe.ExecTypeEnum;
import com.example.fix.sbe.OrdStatusEnum;
import com.example.fix.sbe.SideEnum;

import java.time.Instant;
import java.util.UUID;

/**
 * Data class representing an Execution Report message (FIX MsgType=8).
 */
public class ExecutionReportMessage {
    private String orderID;
    private String clOrdID;
    private String execID;
    private ExecTypeEnum execType;
    private OrdStatusEnum ordStatus;
    private String symbol;
    private SideEnum side;
    private long orderQty;
    private long price; // Price with 4 decimal places (multiply by 10000)
    private long lastQty;
    private long lastPx; // Last price with 4 decimal places
    private long transactTime; // UTC timestamp in nanoseconds

    public ExecutionReportMessage() {
        this.transactTime = Instant.now().toEpochMilli() * 1_000_000; // Convert to nanoseconds
        this.execID = generateExecID();
        this.orderID = generateOrderID();
    }

    public ExecutionReportMessage(String clOrdID, String symbol, SideEnum side, long orderQty, 
                                 double priceDecimal, ExecTypeEnum execType, OrdStatusEnum ordStatus) {
        this();
        this.clOrdID = clOrdID;
        this.symbol = symbol;
        this.side = side;
        this.orderQty = orderQty;
        this.price = (long) (priceDecimal * 10000); // Convert to fixed point
        this.execType = execType;
        this.ordStatus = ordStatus;
        
        // For acknowledgment, set lastQty and lastPx based on execution type
        if (execType == ExecTypeEnum.NEW) {
            this.lastQty = 0;
            this.lastPx = 0;
        } else {
            this.lastQty = orderQty;
            this.lastPx = this.price;
        }
    }

    /**
     * Creates an ExecutionReport as acknowledgment for a NewOrderSingle.
     */
    public static ExecutionReportMessage createAcknowledgment(NewOrderSingleMessage newOrder) {
        ExecutionReportMessage execReport = new ExecutionReportMessage();
        execReport.setOrderID(execReport.generateOrderID());
        execReport.setClOrdID(newOrder.getClOrdID());
        execReport.setSymbol(newOrder.getSymbol());
        execReport.setSide(newOrder.getSide());
        execReport.setOrderQty(newOrder.getOrderQty());
        execReport.setPrice(newOrder.getPrice());
        execReport.setExecType(ExecTypeEnum.NEW);
        execReport.setOrdStatus(OrdStatusEnum.NEW);
        execReport.setLastQty(0); // No execution yet
        execReport.setLastPx(0); // No execution price yet
        return execReport;
    }

    /**
     * Creates an ExecutionReport for a fill.
     */
    public static ExecutionReportMessage createFill(NewOrderSingleMessage newOrder, long fillQty, double fillPrice) {
        ExecutionReportMessage execReport = new ExecutionReportMessage();
        execReport.setOrderID(execReport.generateOrderID());
        execReport.setClOrdID(newOrder.getClOrdID());
        execReport.setSymbol(newOrder.getSymbol());
        execReport.setSide(newOrder.getSide());
        execReport.setOrderQty(newOrder.getOrderQty());
        execReport.setPrice(newOrder.getPrice());
        execReport.setLastQty(fillQty);
        execReport.setLastPxFromDecimal(fillPrice);
        
        if (fillQty >= newOrder.getOrderQty()) {
            execReport.setExecType(ExecTypeEnum.FILL);
            execReport.setOrdStatus(OrdStatusEnum.FILLED);
        } else {
            execReport.setExecType(ExecTypeEnum.PARTIAL_FILL);
            execReport.setOrdStatus(OrdStatusEnum.PARTIALLY_FILLED);
        }
        
        return execReport;
    }

    private String generateExecID() {
        // Use last 9 digits of timestamp + 3-digit random to stay within 20 chars
        long timestamp = System.currentTimeMillis() % 1000000000L; // Last 9 digits
        int random = (int)(Math.random() * 1000); // 3 digits
        return String.format("EXEC_%09d_%03d", timestamp, random);
    }

    private String generateOrderID() {
        // Use last 10 digits of timestamp + 3-digit random to stay within 20 chars
        long timestamp = System.currentTimeMillis() % 10000000000L; // Last 10 digits
        int random = (int)(Math.random() * 1000); // 3 digits
        return String.format("ORD_%010d_%03d", timestamp, random);
    }

    // Getters and setters
    public String getOrderID() {
        return orderID;
    }

    public void setOrderID(String orderID) {
        this.orderID = orderID;
    }

    public String getClOrdID() {
        return clOrdID;
    }

    public void setClOrdID(String clOrdID) {
        this.clOrdID = clOrdID;
    }

    public String getExecID() {
        return execID;
    }

    public void setExecID(String execID) {
        this.execID = execID;
    }

    public ExecTypeEnum getExecType() {
        return execType;
    }

    public void setExecType(ExecTypeEnum execType) {
        this.execType = execType;
    }

    public OrdStatusEnum getOrdStatus() {
        return ordStatus;
    }

    public void setOrdStatus(OrdStatusEnum ordStatus) {
        this.ordStatus = ordStatus;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public SideEnum getSide() {
        return side;
    }

    public void setSide(SideEnum side) {
        this.side = side;
    }

    public long getOrderQty() {
        return orderQty;
    }

    public void setOrderQty(long orderQty) {
        this.orderQty = orderQty;
    }

    public long getPrice() {
        return price;
    }

    public void setPrice(long price) {
        this.price = price;
    }

    public double getPriceAsDecimal() {
        return price / 10000.0;
    }

    public void setPriceFromDecimal(double priceDecimal) {
        this.price = (long) (priceDecimal * 10000);
    }

    public long getLastQty() {
        return lastQty;
    }

    public void setLastQty(long lastQty) {
        this.lastQty = lastQty;
    }

    public long getLastPx() {
        return lastPx;
    }

    public void setLastPx(long lastPx) {
        this.lastPx = lastPx;
    }

    public double getLastPxAsDecimal() {
        return lastPx / 10000.0;
    }

    public void setLastPxFromDecimal(double lastPxDecimal) {
        this.lastPx = (long) (lastPxDecimal * 10000);
    }

    public long getTransactTime() {
        return transactTime;
    }

    public void setTransactTime(long transactTime) {
        this.transactTime = transactTime;
    }

    public void setTransactTimeFromInstant(Instant instant) {
        this.transactTime = instant.toEpochMilli() * 1_000_000;
    }

    public Instant getTransactTimeAsInstant() {
        return Instant.ofEpochMilli(transactTime / 1_000_000);
    }

    @Override
    public String toString() {
        return "ExecutionReportMessage{" +
                "orderID='" + orderID + '\'' +
                ", clOrdID='" + clOrdID + '\'' +
                ", execID='" + execID + '\'' +
                ", execType=" + execType +
                ", ordStatus=" + ordStatus +
                ", symbol='" + symbol + '\'' +
                ", side=" + side +
                ", orderQty=" + orderQty +
                ", price=" + getPriceAsDecimal() +
                ", lastQty=" + lastQty +
                ", lastPx=" + getLastPxAsDecimal() +
                ", transactTime=" + getTransactTimeAsInstant() +
                '}';
    }
}