package com.example.fix.message;

import com.example.fix.sbe.OrdTypeEnum;
import com.example.fix.sbe.SideEnum;
import com.example.fix.sbe.TimeInForceEnum;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class NewOrderSingleEncoderTest {

    private NewOrderSingleEncoder encoder;
    private NewOrderSingleMessage validMessage;

    @BeforeEach
    void setUp() {
        encoder = new NewOrderSingleEncoder();
        
        validMessage = new NewOrderSingleMessage();
        validMessage.setClOrdID("ORDER123");
        validMessage.setSymbol("AAPL");
        validMessage.setSide(SideEnum.BUY);
        validMessage.setOrderQty(100);
        validMessage.setPriceFromDecimal(150.25);
        validMessage.setOrdType(OrdTypeEnum.LIMIT);
        validMessage.setTimeInForce(TimeInForceEnum.DAY);
        validMessage.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);
    }

    @Test
    void testEncodeValidMessage() throws MessageEncodingException {
        UnsafeBuffer result = encoder.encode(validMessage);
        
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testEncodeNullMessage() {
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(null);
        });
        
        assertEquals("Message cannot be null", exception.getMessage());
    }

    @Test
    void testEncodeMessageWithNullClOrdID() {
        validMessage.setClOrdID(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("ClOrdID"));
    }

    @Test
    void testEncodeMessageWithEmptyClOrdID() {
        validMessage.setClOrdID("");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("ClOrdID"));
    }

    @Test
    void testEncodeMessageWithLongClOrdID() {
        validMessage.setClOrdID("THIS_IS_A_VERY_LONG_CLIENT_ORDER_ID_THAT_EXCEEDS_LIMIT");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("ClOrdID too long"));
    }

    @Test
    void testEncodeMessageWithNullSymbol() {
        validMessage.setSymbol(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Symbol"));
    }

    @Test
    void testEncodeMessageWithEmptySymbol() {
        validMessage.setSymbol("");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Symbol"));
    }

    @Test
    void testEncodeMessageWithLongSymbol() {
        validMessage.setSymbol("VERY_LONG_SYMBOL_NAME");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Symbol too long"));
    }

    @Test
    void testEncodeMessageWithNullSide() {
        validMessage.setSide(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Side is required"));
    }

    @Test
    void testEncodeMessageWithZeroOrderQty() {
        validMessage.setOrderQty(0);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrderQty must be positive"));
    }

    @Test
    void testEncodeMessageWithNegativeOrderQty() {
        validMessage.setOrderQty(-100);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrderQty must be positive"));
    }

    @Test
    void testEncodeMessageWithNegativePrice() {
        validMessage.setPriceFromDecimal(-10.50);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Price cannot be negative"));
    }

    @Test
    void testEncodeMessageWithNullOrdType() {
        validMessage.setOrdType(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrdType is required"));
    }

    @Test
    void testEncodeMessageWithNullTimeInForce() {
        validMessage.setTimeInForce(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("TimeInForce is required"));
    }

    @Test
    void testEncodeMessageWithZeroTransactTime() {
        validMessage.setTransactTime(0);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("TransactTime must be positive"));
    }

    @Test
    void testEncodeMessageWithNegativeTransactTime() {
        validMessage.setTransactTime(-1000);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("TransactTime must be positive"));
    }

    @Test
    void testEncoderWithCustomBufferSize() {
        NewOrderSingleEncoder customEncoder = new NewOrderSingleEncoder(2048);
        assertEquals(2048, customEncoder.getBufferCapacity());
        
        assertDoesNotThrow(() -> {
            customEncoder.encode(validMessage);
        });
    }

    @Test
    void testBuilderPattern() {
        NewOrderSingleMessage message = NewOrderSingleEncoder.builder()
                .clOrdID("BUILDER123")
                .symbol("MSFT")
                .side(SideEnum.SELL)
                .orderQty(200)
                .price(300.75)
                .ordType(OrdTypeEnum.MARKET)
                .timeInForce(TimeInForceEnum.GTC)
                .transactTime(System.nanoTime())
                .build();

        assertEquals("BUILDER123", message.getClOrdID());
        assertEquals("MSFT", message.getSymbol());
        assertEquals(SideEnum.SELL, message.getSide());
        assertEquals(200, message.getOrderQty());
        assertEquals(300.75, message.getPriceAsDecimal(), 0.01);
        assertEquals(OrdTypeEnum.MARKET, message.getOrdType());
        assertEquals(TimeInForceEnum.GTC, message.getTimeInForce());
        assertTrue(message.getTransactTime() > 0);
    }

    @Test
    void testEncodeBuiltMessage() throws MessageEncodingException {
        NewOrderSingleMessage message = NewOrderSingleEncoder.builder()
                .clOrdID("BUILD456")
                .symbol("GOOGL")
                .side(SideEnum.BUY)
                .orderQty(50)
                .price(2500.00)
                .ordType(OrdTypeEnum.LIMIT)
                .timeInForce(TimeInForceEnum.IOC)
                .transactTime(Instant.now().toEpochMilli() * 1_000_000)
                .build();

        UnsafeBuffer result = encoder.encode(message);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testEncodeMultipleMessages() throws MessageEncodingException {
        // Test that encoder can be reused
        UnsafeBuffer result1 = encoder.encode(validMessage);
        
        NewOrderSingleMessage message2 = NewOrderSingleEncoder.builder()
                .clOrdID("ORDER456")
                .symbol("TSLA")
                .side(SideEnum.SELL)
                .orderQty(75)
                .price(800.50)
                .ordType(OrdTypeEnum.STOP)
                .timeInForce(TimeInForceEnum.FOK)
                .transactTime(Instant.now().toEpochMilli() * 1_000_000)
                .build();
        
        UnsafeBuffer result2 = encoder.encode(message2);
        
        assertNotNull(result1);
        assertNotNull(result2);
        assertTrue(result1.capacity() > 0);
        assertTrue(result2.capacity() > 0);
    }

    @Test
    void testEncodeWithZeroPrice() throws MessageEncodingException {
        validMessage.setPriceFromDecimal(0.0);
        
        // Zero price should be allowed (for market orders)
        UnsafeBuffer result = encoder.encode(validMessage);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testEncodeWithMaxLengthFields() throws MessageEncodingException {
        validMessage.setClOrdID("12345678901234567890"); // Exactly 20 chars
        validMessage.setSymbol("123456789012"); // Exactly 12 chars
        
        UnsafeBuffer result = encoder.encode(validMessage);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }
}