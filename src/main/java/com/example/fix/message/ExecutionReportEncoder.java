package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;

/**
 * Encoder for ExecutionReport messages using SBE format.
 */
public class ExecutionReportEncoder {
    private static final Logger logger = LoggerFactory.getLogger(ExecutionReportEncoder.class);
    
    private static final int INITIAL_BUFFER_SIZE = 1024;
    
    private final MessageHeaderEncoder headerEncoder = new MessageHeaderEncoder();
    private final com.example.fix.sbe.ExecutionReportEncoder sbeEncoder = new com.example.fix.sbe.ExecutionReportEncoder();
    private final UnsafeBuffer buffer;

    public ExecutionReportEncoder() {
        this.buffer = new UnsafeBuffer(ByteBuffer.allocateDirect(INITIAL_BUFFER_SIZE));
    }

    public ExecutionReportEncoder(int bufferSize) {
        this.buffer = new UnsafeBuffer(ByteBuffer.allocateDirect(bufferSize));
    }

    /**
     * Encodes an ExecutionReport message to SBE format.
     *
     * @param message the message to encode
     * @return encoded message buffer
     * @throws MessageEncodingException if encoding fails
     */
    public UnsafeBuffer encode(ExecutionReportMessage message) throws MessageEncodingException {
        if (message == null) {
            throw new MessageEncodingException("Message cannot be null");
        }

        try {
            validateMessage(message);
            
            // Reset buffer position
            buffer.setMemory(0, buffer.capacity(), (byte) 0);
            
            // Encode message header
            headerEncoder.wrap(buffer, 0);
            headerEncoder.blockLength(sbeEncoder.sbeBlockLength())
                         .templateId(sbeEncoder.sbeTemplateId())
                         .schemaId(sbeEncoder.sbeSchemaId())
                         .version(sbeEncoder.sbeSchemaVersion());

            // Encode message body
            int offset = headerEncoder.encodedLength();
            sbeEncoder.wrap(buffer, offset);

            // First encode fixed fields
            sbeEncoder.execType(message.getExecType())
                     .ordStatus(message.getOrdStatus())
                     .side(message.getSide())
                     .orderQty(message.getOrderQty())
                     .price(message.getPrice())
                     .lastQty(message.getLastQty())
                     .lastPx(message.getLastPx())
                     .transactTime(message.getTransactTime());
            
            // Then encode variable length fields (this sets the lengths and appends data)
            encodeOrderID(message.getOrderID());
            encodeClOrdID(message.getClOrdID());
            encodeExecID(message.getExecID());
            encodeSymbol(message.getSymbol());

            // Calculate actual total length including variable-length fields
            int totalLength = sbeEncoder.limit();
            
            logger.debug("Encoded ExecutionReport message: clOrdID={}, execID={}, execType={}, totalLength={}", 
                        message.getClOrdID(), message.getExecID(), message.getExecType(), totalLength);

            // Create result buffer with exact size
            UnsafeBuffer result = new UnsafeBuffer(ByteBuffer.allocate(totalLength));
            result.putBytes(0, buffer, 0, totalLength);
            
            return result;

        } catch (Exception e) {
            throw new MessageEncodingException("Failed to encode ExecutionReport message: " + e.getMessage(), e);
        }
    }

    /**
     * Encodes OrderID field using VarStringEncodingEncoder.
     */
    private void encodeOrderID(String orderID) throws MessageEncodingException {
        if (orderID == null || orderID.isEmpty()) {
            throw new MessageEncodingException("OrderID cannot be null or empty");
        }
        
        if (orderID.length() > 20) {
            throw new MessageEncodingException("OrderID too long: " + orderID.length() + " (max 20)");
        }

        byte[] orderIDBytes = orderID.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var orderIDEncoder = sbeEncoder.orderID();
        orderIDEncoder.length(orderIDBytes.length);
        // Append string data at the current limit (after fixed fields)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), orderIDBytes, 0, orderIDBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + orderIDBytes.length);
    }

    /**
     * Encodes ClOrdID field using VarStringEncodingEncoder.
     */
    private void encodeClOrdID(String clOrdID) throws MessageEncodingException {
        if (clOrdID == null || clOrdID.isEmpty()) {
            throw new MessageEncodingException("ClOrdID cannot be null or empty");
        }
        
        if (clOrdID.length() > 20) {
            throw new MessageEncodingException("ClOrdID too long: " + clOrdID.length() + " (max 20)");
        }

        byte[] clOrdIDBytes = clOrdID.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var clOrdIDEncoder = sbeEncoder.clOrdID();
        clOrdIDEncoder.length(clOrdIDBytes.length);
        // Append string data at the current limit (after OrderID data)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), clOrdIDBytes, 0, clOrdIDBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + clOrdIDBytes.length);
    }

    /**
     * Encodes ExecID field using VarStringEncodingEncoder.
     */
    private void encodeExecID(String execID) throws MessageEncodingException {
        if (execID == null || execID.isEmpty()) {
            throw new MessageEncodingException("ExecID cannot be null or empty");
        }
        
        if (execID.length() > 20) {
            throw new MessageEncodingException("ExecID too long: " + execID.length() + " (max 20)");
        }

        byte[] execIDBytes = execID.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var execIDEncoder = sbeEncoder.execID();
        execIDEncoder.length(execIDBytes.length);
        // Append string data at the current limit (after ClOrdID data)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), execIDBytes, 0, execIDBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + execIDBytes.length);
    }

    /**
     * Encodes Symbol field using VarStringEncodingEncoder.
     */
    private void encodeSymbol(String symbol) throws MessageEncodingException {
        if (symbol == null || symbol.isEmpty()) {
            throw new MessageEncodingException("Symbol cannot be null or empty");
        }
        
        if (symbol.length() > 12) {
            throw new MessageEncodingException("Symbol too long: " + symbol.length() + " (max 12)");
        }

        byte[] symbolBytes = symbol.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var symbolEncoder = sbeEncoder.symbol();
        symbolEncoder.length(symbolBytes.length);
        // Append string data at the current limit (after ExecID data)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), symbolBytes, 0, symbolBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + symbolBytes.length);
    }

    /**
     * Validates the message before encoding.
     */
    private void validateMessage(ExecutionReportMessage message) throws MessageEncodingException {
        if (message.getOrderID() == null || message.getOrderID().trim().isEmpty()) {
            throw new MessageEncodingException("OrderID is required");
        }
        
        if (message.getClOrdID() == null || message.getClOrdID().trim().isEmpty()) {
            throw new MessageEncodingException("ClOrdID is required");
        }
        
        if (message.getExecID() == null || message.getExecID().trim().isEmpty()) {
            throw new MessageEncodingException("ExecID is required");
        }
        
        if (message.getExecType() == null) {
            throw new MessageEncodingException("ExecType is required");
        }
        
        if (message.getOrdStatus() == null) {
            throw new MessageEncodingException("OrdStatus is required");
        }
        
        if (message.getSymbol() == null || message.getSymbol().trim().isEmpty()) {
            throw new MessageEncodingException("Symbol is required");
        }
        
        if (message.getSide() == null) {
            throw new MessageEncodingException("Side is required");
        }
        
        if (message.getOrderQty() <= 0) {
            throw new MessageEncodingException("OrderQty must be positive: " + message.getOrderQty());
        }
        
        if (message.getPrice() < 0) {
            throw new MessageEncodingException("Price cannot be negative: " + message.getPriceAsDecimal());
        }
        
        if (message.getLastQty() < 0) {
            throw new MessageEncodingException("LastQty cannot be negative: " + message.getLastQty());
        }
        
        if (message.getLastPx() < 0) {
            throw new MessageEncodingException("LastPx cannot be negative: " + message.getLastPxAsDecimal());
        }
        
        if (message.getTransactTime() <= 0) {
            throw new MessageEncodingException("TransactTime must be positive: " + message.getTransactTime());
        }
    }

    /**
     * Gets the current buffer capacity.
     */
    public int getBufferCapacity() {
        return buffer.capacity();
    }

    /**
     * Creates a builder for ExecutionReport messages.
     */
    public static ExecutionReportBuilder builder() {
        return new ExecutionReportBuilder();
    }

    /**
     * Builder class for creating ExecutionReport messages.
     */
    public static class ExecutionReportBuilder {
        private final ExecutionReportMessage message = new ExecutionReportMessage();

        public ExecutionReportBuilder orderID(String orderID) {
            message.setOrderID(orderID);
            return this;
        }

        public ExecutionReportBuilder clOrdID(String clOrdID) {
            message.setClOrdID(clOrdID);
            return this;
        }

        public ExecutionReportBuilder execID(String execID) {
            message.setExecID(execID);
            return this;
        }

        public ExecutionReportBuilder execType(ExecTypeEnum execType) {
            message.setExecType(execType);
            return this;
        }

        public ExecutionReportBuilder ordStatus(OrdStatusEnum ordStatus) {
            message.setOrdStatus(ordStatus);
            return this;
        }

        public ExecutionReportBuilder symbol(String symbol) {
            message.setSymbol(symbol);
            return this;
        }

        public ExecutionReportBuilder side(SideEnum side) {
            message.setSide(side);
            return this;
        }

        public ExecutionReportBuilder orderQty(long orderQty) {
            message.setOrderQty(orderQty);
            return this;
        }

        public ExecutionReportBuilder price(double price) {
            message.setPriceFromDecimal(price);
            return this;
        }

        public ExecutionReportBuilder lastQty(long lastQty) {
            message.setLastQty(lastQty);
            return this;
        }

        public ExecutionReportBuilder lastPx(double lastPx) {
            message.setLastPxFromDecimal(lastPx);
            return this;
        }

        public ExecutionReportBuilder transactTime(long transactTime) {
            message.setTransactTime(transactTime);
            return this;
        }

        public ExecutionReportMessage build() {
            return message;
        }
    }
}