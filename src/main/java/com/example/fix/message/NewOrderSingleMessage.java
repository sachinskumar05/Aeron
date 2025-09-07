package com.example.fix.message;

import com.example.fix.sbe.OrdTypeEnum;
import com.example.fix.sbe.SideEnum;
import com.example.fix.sbe.TimeInForceEnum;

import java.time.Instant;

/**
 * Data class representing a New Order Single message (FIX MsgType=D).
 */
public class NewOrderSingleMessage {
    private String clOrdID;
    private String symbol;
    private SideEnum side;
    private long orderQty;
    private long price; // Price with 4 decimal places (multiply by 10000)
    private OrdTypeEnum ordType;
    private TimeInForceEnum timeInForce;
    private long transactTime; // UTC timestamp in nanoseconds

    public NewOrderSingleMessage() {
        this.transactTime = Instant.now().toEpochMilli() * 1_000_000; // Convert to nanoseconds
    }

    public NewOrderSingleMessage(String clOrdID, String symbol, SideEnum side, long orderQty, 
                                double priceDecimal, OrdTypeEnum ordType, TimeInForceEnum timeInForce) {
        this.clOrdID = clOrdID;
        this.symbol = symbol;
        this.side = side;
        this.orderQty = orderQty;
        this.price = (long) (priceDecimal * 10000); // Convert to fixed point
        this.ordType = ordType;
        this.timeInForce = timeInForce;
        this.transactTime = Instant.now().toEpochMilli() * 1_000_000;
    }

    // Getters and setters
    public String getClOrdID() {
        return clOrdID;
    }

    public void setClOrdID(String clOrdID) {
        this.clOrdID = clOrdID;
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

    public OrdTypeEnum getOrdType() {
        return ordType;
    }

    public void setOrdType(OrdTypeEnum ordType) {
        this.ordType = ordType;
    }

    public TimeInForceEnum getTimeInForce() {
        return timeInForce;
    }

    public void setTimeInForce(TimeInForceEnum timeInForce) {
        this.timeInForce = timeInForce;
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
        return "NewOrderSingleMessage{" +
                "clOrdID='" + clOrdID + '\'' +
                ", symbol='" + symbol + '\'' +
                ", side=" + side +
                ", orderQty=" + orderQty +
                ", price=" + getPriceAsDecimal() +
                ", ordType=" + ordType +
                ", timeInForce=" + timeInForce +
                ", transactTime=" + getTransactTimeAsInstant() +
                '}';
    }
}