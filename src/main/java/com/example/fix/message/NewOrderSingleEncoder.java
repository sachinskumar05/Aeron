package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Encoder for NewOrderSingle messages using SBE format.
 */
public class NewOrderSingleEncoder {
    private static final Logger logger = LoggerFactory.getLogger(NewOrderSingleEncoder.class);
    private static final int MAX_STRING_LENGTH = 20;
    
    private static final int INITIAL_BUFFER_SIZE = 1024;
    
    private final MessageHeaderEncoder headerEncoder = new MessageHeaderEncoder();
    private final com.example.fix.sbe.NewOrderSingleEncoder sbeEncoder = new com.example.fix.sbe.NewOrderSingleEncoder();
    private final UnsafeBuffer buffer;

    public NewOrderSingleEncoder() {
        this.buffer = new UnsafeBuffer(ByteBuffer.allocateDirect(INITIAL_BUFFER_SIZE));
    }

    public NewOrderSingleEncoder(int bufferSize) {
        this.buffer = new UnsafeBuffer(ByteBuffer.allocateDirect(bufferSize));
    }

    /**
     * Encodes a NewOrderSingle message to SBE format.
     *
     * @param message the message to encode
     * @return encoded message buffer
     * @throws MessageEncodingException if encoding fails
     */
    public UnsafeBuffer encode(NewOrderSingleMessage message) throws MessageEncodingException {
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
            sbeEncoder.side(message.getSide())
                     .orderQty(message.getOrderQty())
                     .price(message.getPrice())
                     .ordType(message.getOrdType())
                     .timeInForce(message.getTimeInForce())
                     .transactTime(message.getTransactTime());
            
            // Then encode variable length fields (this sets the lengths and appends data)
            encodeClOrdID(message.getClOrdID());
            encodeSymbol(message.getSymbol());

            // Calculate actual total length including variable-length fields
            int totalLength = sbeEncoder.limit();
            
            logger.debug("Encoded NewOrderSingle message: clOrdID={}, symbol={}, totalLength={}", 
                        message.getClOrdID(), message.getSymbol(), totalLength);

            // Create result buffer with exact size
            UnsafeBuffer result = new UnsafeBuffer(ByteBuffer.allocate(totalLength));
            result.putBytes(0, buffer, 0, totalLength);
            
            return result;

        } catch (Exception e) {
            throw new MessageEncodingException("Failed to encode NewOrderSingle message: " + e.getMessage(), e);
        }
    }

    /**
     * Encodes ClOrdID field.
     */
    private int encodeClOrdID(String clOrdID, int offset) throws MessageEncodingException {
        if (clOrdID == null || clOrdID.isEmpty()) {
            throw new MessageEncodingException("ClOrdID cannot be null or empty");
        }
        
        if (clOrdID.length() > 20) {
            throw new MessageEncodingException("ClOrdID too long: " + clOrdID.length() + " (max 20)");
        }

        byte[] clOrdIDBytes = clOrdID.getBytes();
        var clOrdIDEncoder = sbeEncoder.clOrdID();
        clOrdIDEncoder.length(clOrdIDBytes.length);
        
        // Write the string data directly to the buffer after the length
        clOrdIDEncoder.buffer().putBytes(clOrdIDEncoder.offset() + 4, clOrdIDBytes);
        
        return offset + clOrdIDBytes.length + 4; // 4 bytes for length prefix
    }

    /**
     * Encodes Symbol field.
     */
    private int encodeSymbol(String symbol, int offset) throws MessageEncodingException {
        if (symbol == null || symbol.isEmpty()) {
            throw new MessageEncodingException("Symbol cannot be null or empty");
        }
        
        if (symbol.length() > 12) {
            throw new MessageEncodingException("Symbol too long: " + symbol.length() + " (max 12)");
        }

        byte[] symbolBytes = symbol.getBytes();
        var symbolEncoder = sbeEncoder.symbol();
        symbolEncoder.length(symbolBytes.length);
        
        // Write the string data directly to the buffer after the length
        symbolEncoder.buffer().putBytes(symbolEncoder.offset() + 4, symbolBytes);
        
        return offset + symbolBytes.length + 4; // 4 bytes for length prefix
    }

    /**
     * Validates the message before encoding.
     */
    private void validateMessage(NewOrderSingleMessage message) throws MessageEncodingException {
        if (message.getClOrdID() == null || message.getClOrdID().trim().isEmpty()) {
            throw new MessageEncodingException("ClOrdID is required");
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
        
        if (message.getOrdType() == null) {
            throw new MessageEncodingException("OrdType is required");
        }
        
        if (message.getTimeInForce() == null) {
            throw new MessageEncodingException("TimeInForce is required");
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
     * Creates a builder for NewOrderSingle messages.
     */
    public static NewOrderSingleBuilder builder() {
        return new NewOrderSingleBuilder();
    }

    /**
     * Builder class for creating NewOrderSingle messages.
     */
    public static class NewOrderSingleBuilder {
        private final NewOrderSingleMessage message = new NewOrderSingleMessage();

        public NewOrderSingleBuilder clOrdID(String clOrdID) {
            message.setClOrdID(clOrdID);
            return this;
        }

        public NewOrderSingleBuilder symbol(String symbol) {
            message.setSymbol(symbol);
            return this;
        }

        public NewOrderSingleBuilder side(SideEnum side) {
            message.setSide(side);
            return this;
        }

        public NewOrderSingleBuilder orderQty(long orderQty) {
            message.setOrderQty(orderQty);
            return this;
        }

        public NewOrderSingleBuilder price(double price) {
            message.setPriceFromDecimal(price);
            return this;
        }

        public NewOrderSingleBuilder ordType(OrdTypeEnum ordType) {
            message.setOrdType(ordType);
            return this;
        }

        public NewOrderSingleBuilder timeInForce(TimeInForceEnum timeInForce) {
            message.setTimeInForce(timeInForce);
            return this;
        }

        public NewOrderSingleBuilder transactTime(long transactTime) {
            message.setTransactTime(transactTime);
            return this;
        }

        public NewOrderSingleMessage build() {
            return message;
        }
    }

    /**
     * Encodes ClOrdID field using VarStringEncodingEncoder.
     */
    private void encodeClOrdID(String clOrdID) throws MessageEncodingException {
        if (clOrdID == null || clOrdID.isEmpty()) {
            throw new MessageEncodingException("ClOrdID cannot be null or empty");
        }

        byte[] clOrdIDBytes = clOrdID.getBytes(StandardCharsets.UTF_8);
        if (clOrdIDBytes.length > MAX_STRING_LENGTH) {
            throw new MessageEncodingException("ClOrdID too long: " + clOrdIDBytes.length + " > " + MAX_STRING_LENGTH);
        }
        
        var clOrdIDEncoder = sbeEncoder.clOrdID();
        clOrdIDEncoder.length(clOrdIDBytes.length);
        // Append string data at the current limit (after fixed fields)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), clOrdIDBytes, 0, clOrdIDBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + clOrdIDBytes.length);
    }

    /**
     * Encodes Symbol field using VarStringEncodingEncoder.
     */
    private void encodeSymbol(String symbol) throws MessageEncodingException {
        if (symbol == null || symbol.isEmpty()) {
            throw new MessageEncodingException("Symbol cannot be null or empty");
        }

        byte[] symbolBytes = symbol.getBytes(StandardCharsets.UTF_8);
        if (symbolBytes.length > 12) { // Symbol max length is 12
            throw new MessageEncodingException("Symbol too long: " + symbolBytes.length + " > 12");
        }
        
        var symbolEncoder = sbeEncoder.symbol();
        symbolEncoder.length(symbolBytes.length);
        // Append string data at the current limit (after previous variable data)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), symbolBytes, 0, symbolBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + symbolBytes.length);
    }
}