package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ExecutionReportDecoderTest {

    private ExecutionReportEncoder encoder;
    private ExecutionReportDecoder decoder;
    private ExecutionReportMessage originalMessage;

    @BeforeEach
    void setUp() {
        encoder = new ExecutionReportEncoder();
        decoder = new ExecutionReportDecoder();
        
        originalMessage = new ExecutionReportMessage();
        originalMessage.setOrderID("ORD123");
        originalMessage.setClOrdID("CLORD123");
        originalMessage.setExecID("EXEC123");
        originalMessage.setExecType(ExecTypeEnum.NEW);
        originalMessage.setOrdStatus(OrdStatusEnum.NEW);
        originalMessage.setSymbol("AAPL");
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(100);
        originalMessage.setPriceFromDecimal(150.25);
        originalMessage.setLastQty(0);
        originalMessage.setLastPxFromDecimal(0.0);
        originalMessage.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
    }

    @Test
    void testDecodeValidMessage() throws MessageEncodingException, MessageDecodingException {
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        ExecutionReportMessage decodedMessage = decoder.decode(encodedBuffer);
        
        assertEquals(originalMessage.getOrderID(), decodedMessage.getOrderID());
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getExecID(), decodedMessage.getExecID());
        assertEquals(originalMessage.getExecType(), decodedMessage.getExecType());
        assertEquals(originalMessage.getOrdStatus(), decodedMessage.getOrdStatus());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getLastQty(), decodedMessage.getLastQty());
        assertEquals(originalMessage.getLastPx(), decodedMessage.getLastPx());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());
    }

    @Test
    void testDecodeWithOffset() throws MessageEncodingException, MessageDecodingException {
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        
        // Create a larger buffer with the message at an offset
        UnsafeBuffer largerBuffer = new UnsafeBuffer(new byte[encodedBuffer.capacity() + 100]);
        int offset = 50;
        largerBuffer.putBytes(offset, encodedBuffer, 0, encodedBuffer.capacity());
        
        ExecutionReportMessage decodedMessage = decoder.decode(largerBuffer, offset);
        
        assertEquals(originalMessage.getOrderID(), decodedMessage.getOrderID());
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getExecID(), decodedMessage.getExecID());
    }

    @Test
    void testDecodeFromByteArray() throws MessageEncodingException, MessageDecodingException {
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        byte[] data = new byte[encodedBuffer.capacity()];
        encodedBuffer.getBytes(0, data);
        
        ExecutionReportMessage decodedMessage = decoder.decode(data);
        
        assertEquals(originalMessage.getOrderID(), decodedMessage.getOrderID());
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getExecID(), decodedMessage.getExecID());
    }

    @Test
    void testDecodeNullBuffer() {
        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode((UnsafeBuffer) null);
        });
        
        assertEquals("Buffer cannot be null", exception.getMessage());
    }

    @Test
    void testDecodeNullByteArray() {
        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode((byte[]) null);
        });
        
        assertTrue(exception.getMessage().contains("cannot be null"));
    }

    @Test
    void testDecodeEmptyByteArray() {
        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(new byte[0]);
        });
        
        assertTrue(exception.getMessage().contains("cannot be null or empty"));
    }

    @Test
    void testDecodeInvalidOffset() {
        UnsafeBuffer buffer = new UnsafeBuffer(new byte[100]);
        
        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(buffer, -1);
        });
        
        assertTrue(exception.getMessage().contains("Invalid offset"));
        
        exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(buffer, 200);
        });
        
        assertTrue(exception.getMessage().contains("Invalid offset"));
    }

    @Test
    void testDecodeCorruptedBuffer() {
        UnsafeBuffer corruptedBuffer = new UnsafeBuffer(new byte[100]);
        // Fill with random data
        for (int i = 0; i < 100; i++) {
            corruptedBuffer.putByte(i, (byte) (i % 256));
        }
        
        assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(corruptedBuffer);
        });
    }

    @Test
    void testIsValidMessage() throws MessageEncodingException {
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        
        assertTrue(decoder.isValidMessage(encodedBuffer));
        assertTrue(decoder.isValidMessage(encodedBuffer, 0));
    }

    @Test
    void testIsValidMessageWithInvalidBuffer() {
        UnsafeBuffer invalidBuffer = new UnsafeBuffer(new byte[100]);
        
        assertFalse(decoder.isValidMessage(invalidBuffer));
        assertFalse(decoder.isValidMessage(null));
        assertFalse(decoder.isValidMessage(invalidBuffer, -1));
        assertFalse(decoder.isValidMessage(invalidBuffer, 200));
    }

    @Test
    void testGetMessageLength() throws MessageEncodingException, MessageDecodingException {
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        
        int messageLength = decoder.getMessageLength(encodedBuffer, 0);
        assertTrue(messageLength > 0);
        assertTrue(messageLength <= encodedBuffer.capacity());
    }

    @Test
    void testGetMessageLengthWithInvalidBuffer() {
        assertThrows(MessageDecodingException.class, () -> {
            decoder.getMessageLength(null, 0);
        });
        
        UnsafeBuffer buffer = new UnsafeBuffer(new byte[100]);
        assertThrows(MessageDecodingException.class, () -> {
            decoder.getMessageLength(buffer, -1);
        });
    }

    @Test
    void testStaticMethods() {
        assertTrue(ExecutionReportDecoder.getTemplateId() > 0);
        assertTrue(ExecutionReportDecoder.getSchemaId() > 0);
    }

    @Test
    void testMatchesOrder() throws MessageEncodingException, MessageDecodingException {
        // Create a NewOrderSingle
        NewOrderSingleMessage newOrder = new NewOrderSingleMessage();
        newOrder.setClOrdID("MATCH123");
        newOrder.setSymbol("GOOGL");
        newOrder.setSide(SideEnum.BUY);
        newOrder.setOrderQty(50);
        newOrder.setPriceFromDecimal(2500.00);
        newOrder.setOrdType(OrdTypeEnum.LIMIT);
        newOrder.setTimeInForce(TimeInForceEnum.DAY);
        newOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        // Create matching ExecutionReport
        ExecutionReportMessage matchingExecReport = ExecutionReportMessage.createAcknowledgment(newOrder);
        
        // Create non-matching ExecutionReport
        ExecutionReportMessage nonMatchingExecReport = new ExecutionReportMessage();
        nonMatchingExecReport.setOrderID("DIFFERENT_ORDER");
        nonMatchingExecReport.setClOrdID("DIFFERENT123");
        
        assertTrue(decoder.matchesOrder(matchingExecReport, newOrder));
        assertFalse(decoder.matchesOrder(nonMatchingExecReport, newOrder));
        assertFalse(decoder.matchesOrder(null, newOrder));
        assertFalse(decoder.matchesOrder(matchingExecReport, null));
        assertFalse(decoder.matchesOrder(null, null));
    }

    @Test
    void testDecodeMessageWithDifferentExecTypes() throws MessageEncodingException, MessageDecodingException {
        ExecTypeEnum[] execTypes = {
            ExecTypeEnum.NEW,
            ExecTypeEnum.PARTIAL_FILL,
            ExecTypeEnum.FILL,
            ExecTypeEnum.CANCELED,
            ExecTypeEnum.REJECTED
        };
        
        for (ExecTypeEnum execType : execTypes) {
            originalMessage.setExecType(execType);
            UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
            ExecutionReportMessage decodedMessage = decoder.decode(encodedBuffer);
            assertEquals(execType, decodedMessage.getExecType());
        }
    }

    @Test
    void testDecodeMessageWithDifferentOrdStatuses() throws MessageEncodingException, MessageDecodingException {
        OrdStatusEnum[] ordStatuses = {
            OrdStatusEnum.NEW,
            OrdStatusEnum.PARTIALLY_FILLED,
            OrdStatusEnum.FILLED,
            OrdStatusEnum.CANCELED,
            OrdStatusEnum.REJECTED
        };
        
        for (OrdStatusEnum ordStatus : ordStatuses) {
            originalMessage.setOrdStatus(ordStatus);
            UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
            ExecutionReportMessage decodedMessage = decoder.decode(encodedBuffer);
            assertEquals(ordStatus, decodedMessage.getOrdStatus());
        }
    }

    @Test
    void testDecodeMessageWithDifferentSides() throws MessageEncodingException, MessageDecodingException {
        // Test BUY side
        originalMessage.setSide(SideEnum.BUY);
        UnsafeBuffer buyBuffer = encoder.encode(originalMessage);
        ExecutionReportMessage buyDecoded = decoder.decode(buyBuffer);
        assertEquals(SideEnum.BUY, buyDecoded.getSide());
        
        // Test SELL side
        originalMessage.setSide(SideEnum.SELL);
        UnsafeBuffer sellBuffer = encoder.encode(originalMessage);
        ExecutionReportMessage sellDecoded = decoder.decode(sellBuffer);
        assertEquals(SideEnum.SELL, sellDecoded.getSide());
    }

    @Test
    void testDecodeMessageWithZeroPrices() throws MessageEncodingException, MessageDecodingException {
        originalMessage.setPriceFromDecimal(0.0);
        originalMessage.setLastPxFromDecimal(0.0);
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        ExecutionReportMessage decodedMessage = decoder.decode(encodedBuffer);
        
        assertEquals(0.0, decodedMessage.getPriceAsDecimal(), 0.01);
        assertEquals(0.0, decodedMessage.getLastPxAsDecimal(), 0.01);
    }

    @Test
    void testDecodeMessageWithMaxLengthFields() throws MessageEncodingException, MessageDecodingException {
        originalMessage.setOrderID("12345678901234567890"); // 20 chars
        originalMessage.setClOrdID("12345678901234567890"); // 20 chars
        originalMessage.setExecID("12345678901234567890"); // 20 chars
        originalMessage.setSymbol("123456789012"); // 12 chars
        
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        ExecutionReportMessage decodedMessage = decoder.decode(encodedBuffer);
        
        assertEquals("12345678901234567890", decodedMessage.getOrderID());
        assertEquals("12345678901234567890", decodedMessage.getClOrdID());
        assertEquals("12345678901234567890", decodedMessage.getExecID());
        assertEquals("123456789012", decodedMessage.getSymbol());
    }

    @Test
    void testRoundTripEncodeDecodeMultipleMessages() throws MessageEncodingException, MessageDecodingException {
        // Test multiple different messages
        ExecutionReportMessage[] messages = {
            createTestMessage("ORD1", "CLORD1", "EXEC1", "AAPL", SideEnum.BUY, 100, 150.25, ExecTypeEnum.NEW, OrdStatusEnum.NEW),
            createTestMessage("ORD2", "CLORD2", "EXEC2", "GOOGL", SideEnum.SELL, 50, 2500.75, ExecTypeEnum.FILL, OrdStatusEnum.FILLED),
            createTestMessage("ORD3", "CLORD3", "EXEC3", "MSFT", SideEnum.BUY, 200, 300.50, ExecTypeEnum.PARTIAL_FILL, OrdStatusEnum.PARTIALLY_FILLED),
            createTestMessage("ORD4", "CLORD4", "EXEC4", "TSLA", SideEnum.SELL, 75, 800.25, ExecTypeEnum.CANCELED, OrdStatusEnum.CANCELED)
        };
        
        for (ExecutionReportMessage original : messages) {
            UnsafeBuffer encoded = encoder.encode(original);
            ExecutionReportMessage decoded = decoder.decode(encoded);
            
            assertEquals(original.getOrderID(), decoded.getOrderID());
            assertEquals(original.getClOrdID(), decoded.getClOrdID());
            assertEquals(original.getExecID(), decoded.getExecID());
            assertEquals(original.getExecType(), decoded.getExecType());
            assertEquals(original.getOrdStatus(), decoded.getOrdStatus());
            assertEquals(original.getSymbol(), decoded.getSymbol());
            assertEquals(original.getSide(), decoded.getSide());
            assertEquals(original.getOrderQty(), decoded.getOrderQty());
            assertEquals(original.getPriceAsDecimal(), decoded.getPriceAsDecimal(), 0.01);
            assertEquals(original.getLastQty(), decoded.getLastQty());
            assertEquals(original.getLastPxAsDecimal(), decoded.getLastPxAsDecimal(), 0.01);
        }
    }

    @Test
    void testDecodeAcknowledgmentMessage() throws MessageEncodingException, MessageDecodingException {
        // Create a NewOrderSingle
        NewOrderSingleMessage newOrder = new NewOrderSingleMessage();
        newOrder.setClOrdID("ACK_TEST123");
        newOrder.setSymbol("IBM");
        newOrder.setSide(SideEnum.BUY);
        newOrder.setOrderQty(150);
        newOrder.setPriceFromDecimal(125.75);
        newOrder.setOrdType(OrdTypeEnum.LIMIT);
        newOrder.setTimeInForce(TimeInForceEnum.GTC);
        newOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        // Create acknowledgment
        ExecutionReportMessage ack = ExecutionReportMessage.createAcknowledgment(newOrder);
        
        // Encode and decode
        UnsafeBuffer encoded = encoder.encode(ack);
        ExecutionReportMessage decoded = decoder.decode(encoded);
        
        assertEquals(ack.getClOrdID(), decoded.getClOrdID());
        assertEquals(ExecTypeEnum.NEW, decoded.getExecType());
        assertEquals(OrdStatusEnum.NEW, decoded.getOrdStatus());
        assertEquals(0, decoded.getLastQty());
        assertEquals(0, decoded.getLastPx());
        
        // Should match the original order
        assertTrue(decoder.matchesOrder(decoded, newOrder));
    }

    @Test
    void testDecodeFillMessage() throws MessageEncodingException, MessageDecodingException {
        // Create a NewOrderSingle
        NewOrderSingleMessage newOrder = new NewOrderSingleMessage();
        newOrder.setClOrdID("FILL_TEST123");
        newOrder.setSymbol("NFLX");
        newOrder.setSide(SideEnum.SELL);
        newOrder.setOrderQty(100);
        newOrder.setPriceFromDecimal(400.00);
        newOrder.setOrdType(OrdTypeEnum.LIMIT);
        newOrder.setTimeInForce(TimeInForceEnum.DAY);
        newOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        // Create fill
        ExecutionReportMessage fill = ExecutionReportMessage.createFill(newOrder, 100, 401.25);
        
        // Encode and decode
        UnsafeBuffer encoded = encoder.encode(fill);
        ExecutionReportMessage decoded = decoder.decode(encoded);
        
        assertEquals(fill.getClOrdID(), decoded.getClOrdID());
        assertEquals(ExecTypeEnum.FILL, decoded.getExecType());
        assertEquals(OrdStatusEnum.FILLED, decoded.getOrdStatus());
        assertEquals(100, decoded.getLastQty());
        assertEquals(401.25, decoded.getLastPxAsDecimal(), 0.01);
        
        // Should match the original order
        assertTrue(decoder.matchesOrder(decoded, newOrder));
    }

    private ExecutionReportMessage createTestMessage(String orderID, String clOrdID, String execID, 
                                                   String symbol, SideEnum side, long qty, double price,
                                                   ExecTypeEnum execType, OrdStatusEnum ordStatus) {
        ExecutionReportMessage message = new ExecutionReportMessage();
        message.setOrderID(orderID);
        message.setClOrdID(clOrdID);
        message.setExecID(execID);
        message.setSymbol(symbol);
        message.setSide(side);
        message.setOrderQty(qty);
        message.setPriceFromDecimal(price);
        message.setExecType(execType);
        message.setOrdStatus(ordStatus);
        message.setLastQty(execType == ExecTypeEnum.NEW ? 0 : qty);
        message.setLastPxFromDecimal(execType == ExecTypeEnum.NEW ? 0.0 : price);
        message.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
        return message;
    }
}