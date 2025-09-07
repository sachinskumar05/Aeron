package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.DirectBuffer;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

/**
 * Decoder for ExecutionReport messages from SBE format.
 */
public class ExecutionReportDecoder {
    private static final Logger logger = LoggerFactory.getLogger(ExecutionReportDecoder.class);
    
    private final MessageHeaderDecoder headerDecoder = new MessageHeaderDecoder();
    private final com.example.fix.sbe.ExecutionReportDecoder sbeDecoder = new com.example.fix.sbe.ExecutionReportDecoder();

    /**
     * Decodes an ExecutionReport message from SBE format.
     *
     * @param buffer the buffer containing the encoded message
     * @return decoded ExecutionReport message
     * @throws MessageDecodingException if decoding fails
     */
    public ExecutionReportMessage decode(DirectBuffer buffer) throws MessageDecodingException {
        return decode(buffer, 0);
    }

    /**
     * Decodes an ExecutionReport message from SBE format.
     *
     * @param buffer the buffer containing the encoded message
     * @param offset offset in the buffer
     * @return decoded ExecutionReport message
     * @throws MessageDecodingException if decoding fails
     */
    public ExecutionReportMessage decode(DirectBuffer buffer, int offset) throws MessageDecodingException {
        if (buffer == null) {
            throw new MessageDecodingException("Buffer cannot be null");
        }

        if (offset < 0 || offset >= buffer.capacity()) {
            throw new MessageDecodingException("Invalid offset: " + offset);
        }

        try {
            // Decode message header
            headerDecoder.wrap(buffer, offset);
            
            validateHeader();
            
            // Decode message body
            int messageOffset = offset + headerDecoder.encodedLength();
            sbeDecoder.wrap(buffer, messageOffset, headerDecoder.blockLength(), headerDecoder.version());

            ExecutionReportMessage message = new ExecutionReportMessage();
            
            // Initialize variable data offset for proper string decoding
            initializeVariableDataOffset(messageOffset, headerDecoder.blockLength());
            
            // Decode variable length fields
            message.setOrderID(decodeOrderID());
            message.setClOrdID(decodeClOrdID());
            message.setExecID(decodeExecID());
            message.setSymbol(decodeSymbol());
            
            // Decode fixed fields
            message.setExecType(sbeDecoder.execType());
            message.setOrdStatus(sbeDecoder.ordStatus());
            message.setSide(sbeDecoder.side());
            message.setOrderQty(sbeDecoder.orderQty());
            message.setPrice(sbeDecoder.price());
            message.setLastQty(sbeDecoder.lastQty());
            message.setLastPx(sbeDecoder.lastPx());
            message.setTransactTime(sbeDecoder.transactTime());

            validateDecodedMessage(message);
            
            logger.debug("Decoded ExecutionReport message: clOrdID={}, execID={}, execType={}, ordStatus={}", 
                        message.getClOrdID(), message.getExecID(), message.getExecType(), message.getOrdStatus());

            return message;

        } catch (Exception e) {
            if (e instanceof MessageDecodingException) {
                throw e;
            }
            throw new MessageDecodingException("Failed to decode ExecutionReport message: " + e.getMessage(), e);
        }
    }

    /**
     * Decodes an ExecutionReport message from a byte array.
     *
     * @param data byte array containing the encoded message
     * @return decoded ExecutionReport message
     * @throws MessageDecodingException if decoding fails
     */
    public ExecutionReportMessage decode(byte[] data) throws MessageDecodingException {
        if (data == null || data.length == 0) {
            throw new MessageDecodingException("Data cannot be null or empty");
        }
        
        UnsafeBuffer buffer = new UnsafeBuffer(data);
        return decode(buffer);
    }

    /**
     * Validates the message header.
     */
    private void validateHeader() throws MessageDecodingException {
        if (headerDecoder.templateId() != com.example.fix.sbe.ExecutionReportEncoder.TEMPLATE_ID) {
            throw new MessageDecodingException("Invalid template ID: expected " + 
                com.example.fix.sbe.ExecutionReportEncoder.TEMPLATE_ID + ", got " + headerDecoder.templateId());
        }
        
        if (headerDecoder.schemaId() != com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_ID) {
            throw new MessageDecodingException("Invalid schema ID: expected " + 
                com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_ID + ", got " + headerDecoder.schemaId());
        }
        
        if (headerDecoder.version() != com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_VERSION) {
            logger.warn("Schema version mismatch: expected {}, got {}", 
                       com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_VERSION, headerDecoder.version());
        }
    }

    /**
     * Decodes variable-length string fields using proper SBE pattern.
     */
    private int variableDataOffset;
    
    private void initializeVariableDataOffset(int messageOffset, int blockLength) {
        variableDataOffset = messageOffset + blockLength;
    }

    /**
     * Decodes the OrderID field.
     */
    private String decodeOrderID() throws MessageDecodingException {
        try {
            var orderIDDecoder = sbeDecoder.orderID();
            long length = orderIDDecoder.length();
            
            if (length <= 0) {
                throw new MessageDecodingException("OrderID length is invalid: " + length);
            }
            
            if (length > 20) {
                throw new MessageDecodingException("OrderID length exceeds maximum: " + length);
            }
            
            // Read the string data from after the fixed fields
            byte[] orderIDBytes = new byte[(int)length];
            sbeDecoder.buffer().getBytes(variableDataOffset, orderIDBytes);
            variableDataOffset += length;
            
            String orderID = new String(orderIDBytes, StandardCharsets.UTF_8).trim();
            if (orderID.isEmpty()) {
                throw new MessageDecodingException("OrderID cannot be empty");
            }
            
            return orderID;
            
        } catch (Exception e) {
            throw new MessageDecodingException("Failed to decode OrderID: " + e.getMessage(), e);
        }
    }

    /**
     * Decodes the ClOrdID field.
     */
    private String decodeClOrdID() throws MessageDecodingException {
        try {
            var clOrdIDDecoder = sbeDecoder.clOrdID();
            long length = clOrdIDDecoder.length();
            
            if (length <= 0) {
                throw new MessageDecodingException("ClOrdID length is invalid: " + length);
            }
            
            if (length > 20) {
                throw new MessageDecodingException("ClOrdID length exceeds maximum: " + length);
            }
            
            // Read the string data from after the OrderID data
            byte[] clOrdIDBytes = new byte[(int)length];
            sbeDecoder.buffer().getBytes(variableDataOffset, clOrdIDBytes);
            variableDataOffset += length;
            
            String clOrdID = new String(clOrdIDBytes, StandardCharsets.UTF_8).trim();
            if (clOrdID.isEmpty()) {
                throw new MessageDecodingException("ClOrdID cannot be empty");
            }
            
            return clOrdID;
            
        } catch (Exception e) {
            throw new MessageDecodingException("Failed to decode ClOrdID: " + e.getMessage(), e);
        }
    }

    /**
     * Decodes the ExecID field.
     */
    private String decodeExecID() throws MessageDecodingException {
        try {
            var execIDDecoder = sbeDecoder.execID();
            long length = execIDDecoder.length();
            
            if (length <= 0) {
                throw new MessageDecodingException("ExecID length is invalid: " + length);
            }
            
            if (length > 20) {
                throw new MessageDecodingException("ExecID length exceeds maximum: " + length);
            }
            
            // Read the string data from after the ClOrdID data
            byte[] execIDBytes = new byte[(int)length];
            sbeDecoder.buffer().getBytes(variableDataOffset, execIDBytes);
            variableDataOffset += length;
            
            String execID = new String(execIDBytes, StandardCharsets.UTF_8).trim();
            if (execID.isEmpty()) {
                throw new MessageDecodingException("ExecID cannot be empty");
            }
            
            return execID;
            
        } catch (Exception e) {
            throw new MessageDecodingException("Failed to decode ExecID: " + e.getMessage(), e);
        }
    }

    /**
     * Decodes the Symbol field.
     */
    private String decodeSymbol() throws MessageDecodingException {
        try {
            var symbolDecoder = sbeDecoder.symbol();
            long length = symbolDecoder.length();
            
            if (length <= 0) {
                throw new MessageDecodingException("Symbol length is invalid: " + length);
            }
            
            if (length > 12) {
                throw new MessageDecodingException("Symbol length exceeds maximum: " + length);
            }
            
            // Read the string data from after the ExecID data
            byte[] symbolBytes = new byte[(int)length];
            sbeDecoder.buffer().getBytes(variableDataOffset, symbolBytes);
            variableDataOffset += length;
            
            String symbol = new String(symbolBytes, StandardCharsets.UTF_8).trim();
            if (symbol.isEmpty()) {
                throw new MessageDecodingException("Symbol cannot be empty");
            }
            
            return symbol;
            
        } catch (Exception e) {
            throw new MessageDecodingException("Failed to decode Symbol: " + e.getMessage(), e);
        }
    }

    /**
     * Validates the decoded message.
     */
    private void validateDecodedMessage(ExecutionReportMessage message) throws MessageDecodingException {
        if (message.getOrderID() == null || message.getOrderID().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded OrderID is null or empty");
        }
        
        if (message.getClOrdID() == null || message.getClOrdID().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded ClOrdID is null or empty");
        }
        
        if (message.getExecID() == null || message.getExecID().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded ExecID is null or empty");
        }
        
        if (message.getExecType() == null || message.getExecType() == ExecTypeEnum.NULL_VAL) {
            throw new MessageDecodingException("Decoded ExecType is null or invalid");
        }
        
        if (message.getOrdStatus() == null || message.getOrdStatus() == OrdStatusEnum.NULL_VAL) {
            throw new MessageDecodingException("Decoded OrdStatus is null or invalid");
        }
        
        if (message.getSymbol() == null || message.getSymbol().trim().isEmpty()) {
            throw new MessageDecodingException("Decoded Symbol is null or empty");
        }
        
        if (message.getSide() == null || message.getSide() == SideEnum.NULL_VAL) {
            throw new MessageDecodingException("Decoded Side is null or invalid");
        }
        
        if (message.getOrderQty() <= 0) {
            throw new MessageDecodingException("Decoded OrderQty is invalid: " + message.getOrderQty());
        }
        
        if (message.getPrice() < 0) {
            throw new MessageDecodingException("Decoded Price is negative: " + message.getPriceAsDecimal());
        }
        
        if (message.getLastQty() < 0) {
            throw new MessageDecodingException("Decoded LastQty is negative: " + message.getLastQty());
        }
        
        if (message.getLastPx() < 0) {
            throw new MessageDecodingException("Decoded LastPx is negative: " + message.getLastPxAsDecimal());
        }
        
        if (message.getTransactTime() <= 0) {
            throw new MessageDecodingException("Decoded TransactTime is invalid: " + message.getTransactTime());
        }
    }

    /**
     * Checks if the buffer contains a valid ExecutionReport message.
     *
     * @param buffer the buffer to check
     * @return true if the buffer contains a valid message header
     */
    public boolean isValidMessage(DirectBuffer buffer) {
        return isValidMessage(buffer, 0);
    }

    /**
     * Checks if the buffer contains a valid ExecutionReport message.
     *
     * @param buffer the buffer to check
     * @param offset offset in the buffer
     * @return true if the buffer contains a valid message header
     */
    public boolean isValidMessage(DirectBuffer buffer, int offset) {
        if (buffer == null || offset < 0 || offset >= buffer.capacity()) {
            return false;
        }

        try {
            headerDecoder.wrap(buffer, offset);
            return headerDecoder.templateId() == com.example.fix.sbe.ExecutionReportEncoder.TEMPLATE_ID &&
                   headerDecoder.schemaId() == com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_ID;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Gets the expected message length from the header.
     *
     * @param buffer the buffer containing the message
     * @param offset offset in the buffer
     * @return expected message length
     * @throws MessageDecodingException if header is invalid
     */
    public int getMessageLength(DirectBuffer buffer, int offset) throws MessageDecodingException {
        if (buffer == null) {
            throw new MessageDecodingException("Buffer cannot be null");
        }

        if (offset < 0 || offset >= buffer.capacity()) {
            throw new MessageDecodingException("Invalid offset: " + offset);
        }

        try {
            headerDecoder.wrap(buffer, offset);
            return headerDecoder.encodedLength() + headerDecoder.blockLength();
        } catch (Exception e) {
            throw new MessageDecodingException("Failed to get message length: " + e.getMessage(), e);
        }
    }

    /**
     * Matches an ExecutionReport to a NewOrderSingle by ClOrdID.
     *
     * @param executionReport the execution report
     * @param newOrder the original new order
     * @return true if ClOrdIDs match
     */
    public boolean matchesOrder(ExecutionReportMessage executionReport, NewOrderSingleMessage newOrder) {
        if (executionReport == null || newOrder == null) {
            return false;
        }
        
        String execClOrdID = executionReport.getClOrdID();
        String orderClOrdID = newOrder.getClOrdID();
        
        return execClOrdID != null && execClOrdID.equals(orderClOrdID);
    }

    /**
     * Gets the template ID for ExecutionReport messages.
     *
     * @return template ID
     */
    public static int getTemplateId() {
        return com.example.fix.sbe.ExecutionReportEncoder.TEMPLATE_ID;
    }

    /**
     * Gets the schema ID for ExecutionReport messages.
     *
     * @return schema ID
     */
    public static int getSchemaId() {
        return com.example.fix.sbe.ExecutionReportEncoder.SCHEMA_ID;
    }
}