package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

/**
 * Decoder for NewOrderSingle messages from SBE format.
 */
public class NewOrderSingleDecoder {
    private static final Logger logger = LoggerFactory.getLogger(NewOrderSingleDecoder.class);
    
    private final MessageHeaderDecoder headerDecoder = new MessageHeaderDecoder();
    private final com.example.fix.sbe.NewOrderSingleDecoder sbeDecoder = new com.example.fix.sbe.NewOrderSingleDecoder();

    /**
     * Decodes a NewOrderSingle message from SBE format.
     *
     * @param buffer the buffer containing the encoded message
     * @return decoded message
     * @throws MessageDecodingException if decoding fails
     */
    public NewOrderSingleMessage decode(UnsafeBuffer buffer) throws MessageDecodingException {
        if (buffer == null) {
            throw new MessageDecodingException("Buffer cannot be null");
        }

        try {
            // Decode message header
            headerDecoder.wrap(buffer, 0);
            
            validateHeader();
            
            // Decode message body
            int offset = headerDecoder.encodedLength();
            sbeDecoder.wrap(buffer, offset, headerDecoder.blockLength(), headerDecoder.version());

            NewOrderSingleMessage message = new NewOrderSingleMessage();
            
            // Decode variable length fields using proper SBE pattern
            // Variable data starts after the fixed fields
            int variableDataOffset = offset + headerDecoder.blockLength();
            
            var clOrdIDDecoder = sbeDecoder.clOrdID();
            long clOrdIDLength = clOrdIDDecoder.length();
            if (clOrdIDLength > 0) {
                byte[] clOrdIDBytes = new byte[(int)clOrdIDLength];
                // Read string data from after the fixed fields
                sbeDecoder.buffer().getBytes(variableDataOffset, clOrdIDBytes);
                String clOrdID = new String(clOrdIDBytes, StandardCharsets.UTF_8).trim();
                if (!clOrdID.isEmpty()) {
                    message.setClOrdID(clOrdID);
                }
                variableDataOffset += clOrdIDLength;
            }
            
            var symbolDecoder = sbeDecoder.symbol();
            long symbolLength = symbolDecoder.length();
            if (symbolLength > 0) {
                byte[] symbolBytes = new byte[(int)symbolLength];
                // Read string data from after the ClOrdID data
                sbeDecoder.buffer().getBytes(variableDataOffset, symbolBytes);
                String symbol = new String(symbolBytes, StandardCharsets.UTF_8).trim();
                if (!symbol.isEmpty()) {
                    message.setSymbol(symbol);
                }
            }
            
            // Decode fixed fields
            message.setSide(sbeDecoder.side());
            message.setOrderQty(sbeDecoder.orderQty());
            message.setPrice(sbeDecoder.price());
            message.setOrdType(sbeDecoder.ordType());
            message.setTimeInForce(sbeDecoder.timeInForce());
            message.setTransactTime(sbeDecoder.transactTime());

            validateDecodedMessage(message);
            
            logger.debug("Decoded NewOrderSingle message: clOrdID={}, symbol={}", 
                        message.getClOrdID(), message.getSymbol());

            return message;

        } catch (Exception e) {
            if (e instanceof MessageDecodingException) {
                throw e;
            }
            throw new MessageDecodingException("Failed to decode NewOrderSingle message: " + e.getMessage(), e);
        }
    }

    /**
     * Validates the message header.
     */
    private void validateHeader() throws MessageDecodingException {
        if (headerDecoder.templateId() != sbeDecoder.sbeTemplateId()) {
            throw new MessageDecodingException(
                String.format("Invalid template ID: expected %d, got %d", 
                    sbeDecoder.sbeTemplateId(), headerDecoder.templateId()));
        }
        
        if (headerDecoder.schemaId() != sbeDecoder.sbeSchemaId()) {
            throw new MessageDecodingException(
                String.format("Invalid schema ID: expected %d, got %d", 
                    sbeDecoder.sbeSchemaId(), headerDecoder.schemaId()));
        }
        
        if (headerDecoder.version() != sbeDecoder.sbeSchemaVersion()) {
            logger.warn("Schema version mismatch: expected {}, got {}", 
                       sbeDecoder.sbeSchemaVersion(), headerDecoder.version());
        }
    }



    /**
     * Validates the decoded message.
     */
    private void validateDecodedMessage(NewOrderSingleMessage message) throws MessageDecodingException {
        if (message.getClOrdID() == null || message.getClOrdID().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded ClOrdID is null or empty");
        }
        
        if (message.getSymbol() == null || message.getSymbol().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded Symbol is null or empty");
        }
        
        if (message.getSide() == null) {
            throw new MessageDecodingException("Decoded Side is null");
        }
        
        if (message.getOrderQty() <= 0) {
            throw new MessageDecodingException("Decoded OrderQty must be positive: " + message.getOrderQty());
        }
        
        if (message.getPrice() < 0) {
            throw new MessageDecodingException("Decoded Price cannot be negative: " + message.getPriceAsDecimal());
        }
        
        if (message.getOrdType() == null) {
            throw new MessageDecodingException("Decoded OrdType is null");
        }
        
        if (message.getTimeInForce() == null) {
            throw new MessageDecodingException("Decoded TimeInForce is null");
        }
        
        if (message.getTransactTime() <= 0) {
            throw new MessageDecodingException("Decoded TransactTime must be positive: " + message.getTransactTime());
        }
    }

    /**
     * Checks if the buffer contains a valid NewOrderSingle message header.
     */
    public boolean isValidMessage(UnsafeBuffer buffer) {
        if (buffer == null || buffer.capacity() < MessageHeaderDecoder.ENCODED_LENGTH) {
            return false;
        }

        try {
            headerDecoder.wrap(buffer, 0);
            return headerDecoder.templateId() == sbeDecoder.sbeTemplateId() &&
                   headerDecoder.schemaId() == sbeDecoder.sbeSchemaId();
        } catch (Exception e) {
            logger.debug("Buffer validation failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Gets the expected template ID for NewOrderSingle messages.
     */
    public int getTemplateId() {
        return sbeDecoder.sbeTemplateId();
    }

    /**
     * Gets the expected schema ID.
     */
    public int getSchemaId() {
        return sbeDecoder.sbeSchemaId();
    }
}