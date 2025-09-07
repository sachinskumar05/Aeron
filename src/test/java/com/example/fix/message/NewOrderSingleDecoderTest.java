package com.example.fix.message;

import com.example.fix.sbe.OrdTypeEnum;
import com.example.fix.sbe.SideEnum;
import com.example.fix.sbe.TimeInForceEnum;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class NewOrderSingleDecoderTest {

    private NewOrderSingleDecoder decoder;
    private NewOrderSingleEncoder encoder;

    @BeforeEach
    void setUp() {
        decoder = new NewOrderSingleDecoder();
        encoder = new NewOrderSingleEncoder();
    }

    @Test
    void testDecodeValidMessage() throws Exception {
        // Create a test message
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("TEST123");
        originalMessage.setSymbol("AAPL");
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(100);
        originalMessage.setPriceFromDecimal(150.25);
        originalMessage.setOrdType(OrdTypeEnum.LIMIT);
        originalMessage.setTimeInForce(TimeInForceEnum.DAY);
        originalMessage.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        // Encode the message
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);

        // Decode the message
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);

        // Verify all fields match
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getPriceAsDecimal(), decodedMessage.getPriceAsDecimal(), 0.0001);
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());
    }

    @Test
    void testDecodeWithMaxLengthFields() throws Exception {
        // Test with maximum length fields
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("12345678901234567890"); // 20 chars max
        originalMessage.setSymbol("ABCDEFGHIJKL"); // 12 chars max
        originalMessage.setSide(SideEnum.SELL);
        originalMessage.setOrderQty(Long.MAX_VALUE);
        originalMessage.setPriceFromDecimal(999999.9999);
        originalMessage.setOrdType(OrdTypeEnum.MARKET);
        originalMessage.setTimeInForce(TimeInForceEnum.IOC);
        originalMessage.setTransactTime(System.nanoTime());

        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);

        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());
    }

    @Test
    void testDecodeWithMinimalValues() throws Exception {
        // Test with minimal valid values
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("1");
        originalMessage.setSymbol("A");
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(1);
        originalMessage.setPriceFromDecimal(0.0001);
        originalMessage.setOrdType(OrdTypeEnum.LIMIT);
        originalMessage.setTimeInForce(TimeInForceEnum.DAY);
        originalMessage.setTransactTime(1);

        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);

        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());
    }

    @Test
    void testDecodeNullBuffer() {
        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(null);
        });
        assertEquals("Buffer cannot be null", exception.getMessage());
    }

    @Test
    void testDecodeEmptyBuffer() {
        UnsafeBuffer emptyBuffer = new UnsafeBuffer(ByteBuffer.allocate(0));
        
        assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(emptyBuffer);
        });
    }

    @Test
    void testDecodeInvalidTemplateId() {
        // Create a buffer with invalid template ID
        UnsafeBuffer buffer = new UnsafeBuffer(ByteBuffer.allocate(100));
        buffer.putShort(0, (short) 8); // blockLength
        buffer.putShort(2, (short) 999); // invalid templateId
        buffer.putShort(4, (short) 1); // schemaId
        buffer.putShort(6, (short) 1); // version

        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(buffer);
        });
        assertTrue(exception.getMessage().contains("Invalid template ID"));
    }

    @Test
    void testDecodeInvalidSchemaId() {
        // Create a buffer with invalid schema ID
        UnsafeBuffer buffer = new UnsafeBuffer(ByteBuffer.allocate(100));
        buffer.putShort(0, (short) 8); // blockLength
        buffer.putShort(2, (short) decoder.getTemplateId()); // correct templateId
        buffer.putShort(4, (short) 999); // invalid schemaId
        buffer.putShort(6, (short) 1); // version

        MessageDecodingException exception = assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(buffer);
        });
        assertTrue(exception.getMessage().contains("Invalid schema ID"));
    }

    @Test
    void testDecodeCorruptedMessage() throws Exception {
        // Create a valid message first
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("TEST123");
        originalMessage.setSymbol("AAPL");
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(100);
        originalMessage.setPriceFromDecimal(150.25);
        originalMessage.setOrdType(OrdTypeEnum.LIMIT);
        originalMessage.setTimeInForce(TimeInForceEnum.DAY);
        originalMessage.setTransactTime(System.nanoTime());

        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        
        // Corrupt the buffer by truncating it
        UnsafeBuffer corruptedBuffer = new UnsafeBuffer(ByteBuffer.allocate(encodedBuffer.capacity() / 2));
        corruptedBuffer.putBytes(0, encodedBuffer, 0, corruptedBuffer.capacity());

        assertThrows(MessageDecodingException.class, () -> {
            decoder.decode(corruptedBuffer);
        });
    }

    @Test
    void testIsValidMessage() throws Exception {
        // Test with valid message
        NewOrderSingleMessage message = new NewOrderSingleMessage();
        message.setClOrdID("TEST123");
        message.setSymbol("AAPL");
        message.setSide(SideEnum.BUY);
        message.setOrderQty(100);
        message.setPriceFromDecimal(150.25);
        message.setOrdType(OrdTypeEnum.LIMIT);
        message.setTimeInForce(TimeInForceEnum.DAY);
        message.setTransactTime(System.nanoTime());

        UnsafeBuffer validBuffer = encoder.encode(message);
        assertTrue(decoder.isValidMessage(validBuffer));

        // Test with null buffer
        assertFalse(decoder.isValidMessage(null));

        // Test with empty buffer
        UnsafeBuffer emptyBuffer = new UnsafeBuffer(ByteBuffer.allocate(0));
        assertFalse(decoder.isValidMessage(emptyBuffer));

        // Test with buffer too small for header
        UnsafeBuffer smallBuffer = new UnsafeBuffer(ByteBuffer.allocate(4));
        assertFalse(decoder.isValidMessage(smallBuffer));

        // Test with invalid template ID
        UnsafeBuffer invalidBuffer = new UnsafeBuffer(ByteBuffer.allocate(100));
        invalidBuffer.putShort(0, (short) 8); // blockLength
        invalidBuffer.putShort(2, (short) 999); // invalid templateId
        invalidBuffer.putShort(4, (short) decoder.getSchemaId()); // correct schemaId
        invalidBuffer.putShort(6, (short) 1); // version
        assertFalse(decoder.isValidMessage(invalidBuffer));
    }

    @Test
    void testGetTemplateId() {
        assertTrue(decoder.getTemplateId() > 0);
    }

    @Test
    void testGetSchemaId() {
        assertTrue(decoder.getSchemaId() > 0);
    }

    @Test
    void testRoundTripEncodeDecodeMultipleMessages() throws Exception {
        // Test multiple different messages to ensure no state leakage
        NewOrderSingleMessage[] messages = {
            createTestMessage("ORDER1", "MSFT", SideEnum.BUY, 50, 300.50),
            createTestMessage("ORDER2", "GOOGL", SideEnum.SELL, 25, 2500.75),
            createTestMessage("ORDER3", "TSLA", SideEnum.BUY, 100, 800.25),
            createTestMessage("ORDER4", "AMZN", SideEnum.SELL, 10, 3200.00)
        };

        for (NewOrderSingleMessage originalMessage : messages) {
            UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
            NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);

            assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
            assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
            assertEquals(originalMessage.getSide(), decodedMessage.getSide());
            assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
            assertEquals(originalMessage.getPriceAsDecimal(), decodedMessage.getPriceAsDecimal(), 0.0001);
            assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
            assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        }
    }

    private NewOrderSingleMessage createTestMessage(String clOrdID, String symbol, SideEnum side, 
                                                   long qty, double price) {
        NewOrderSingleMessage message = new NewOrderSingleMessage();
        message.setClOrdID(clOrdID);
        message.setSymbol(symbol);
        message.setSide(side);
        message.setOrderQty(qty);
        message.setPriceFromDecimal(price);
        message.setOrdType(OrdTypeEnum.LIMIT);
        message.setTimeInForce(TimeInForceEnum.DAY);
        message.setTransactTime(System.nanoTime());
        return message;
    }
}