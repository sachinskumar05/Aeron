package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ExecutionReportEncoderTest {

    private ExecutionReportEncoder encoder;
    private ExecutionReportMessage validMessage;

    @BeforeEach
    void setUp() {
        encoder = new ExecutionReportEncoder();
        
        validMessage = new ExecutionReportMessage();
        validMessage.setOrderID("ORD123");
        validMessage.setClOrdID("CLORD123");
        validMessage.setExecID("EXEC123");
        validMessage.setExecType(ExecTypeEnum.NEW);
        validMessage.setOrdStatus(OrdStatusEnum.NEW);
        validMessage.setSymbol("AAPL");
        validMessage.setSide(SideEnum.BUY);
        validMessage.setOrderQty(100);
        validMessage.setPriceFromDecimal(150.25);
        validMessage.setLastQty(0);
        validMessage.setLastPxFromDecimal(0.0);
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
    void testEncodeMessageWithNullOrderID() {
        validMessage.setOrderID(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrderID"));
    }

    @Test
    void testEncodeMessageWithEmptyOrderID() {
        validMessage.setOrderID("");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrderID"));
    }

    @Test
    void testEncodeMessageWithLongOrderID() {
        validMessage.setOrderID("THIS_IS_A_VERY_LONG_ORDER_ID_THAT_EXCEEDS_LIMIT");
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrderID too long"));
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
    void testEncodeMessageWithNullExecID() {
        validMessage.setExecID(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("ExecID"));
    }

    @Test
    void testEncodeMessageWithNullExecType() {
        validMessage.setExecType(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("ExecType is required"));
    }

    @Test
    void testEncodeMessageWithNullOrdStatus() {
        validMessage.setOrdStatus(null);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("OrdStatus is required"));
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
    void testEncodeMessageWithNegativePrice() {
        validMessage.setPriceFromDecimal(-10.50);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("Price cannot be negative"));
    }

    @Test
    void testEncodeMessageWithNegativeLastQty() {
        validMessage.setLastQty(-10);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("LastQty cannot be negative"));
    }

    @Test
    void testEncodeMessageWithNegativeLastPx() {
        validMessage.setLastPxFromDecimal(-5.25);
        
        MessageEncodingException exception = assertThrows(MessageEncodingException.class, () -> {
            encoder.encode(validMessage);
        });
        
        assertTrue(exception.getMessage().contains("LastPx cannot be negative"));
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
    void testEncoderWithCustomBufferSize() {
        ExecutionReportEncoder customEncoder = new ExecutionReportEncoder(2048);
        assertEquals(2048, customEncoder.getBufferCapacity());
        
        assertDoesNotThrow(() -> {
            customEncoder.encode(validMessage);
        });
    }

    @Test
    void testBuilderPattern() {
        ExecutionReportMessage message = ExecutionReportEncoder.builder()
                .orderID("BUILD_ORD123")
                .clOrdID("BUILD_CLORD123")
                .execID("BUILD_EXEC123")
                .execType(ExecTypeEnum.FILL)
                .ordStatus(OrdStatusEnum.FILLED)
                .symbol("MSFT")
                .side(SideEnum.SELL)
                .orderQty(200)
                .price(300.75)
                .lastQty(200)
                .lastPx(300.75)
                .transactTime(System.nanoTime())
                .build();

        assertEquals("BUILD_ORD123", message.getOrderID());
        assertEquals("BUILD_CLORD123", message.getClOrdID());
        assertEquals("BUILD_EXEC123", message.getExecID());
        assertEquals(ExecTypeEnum.FILL, message.getExecType());
        assertEquals(OrdStatusEnum.FILLED, message.getOrdStatus());
        assertEquals("MSFT", message.getSymbol());
        assertEquals(SideEnum.SELL, message.getSide());
        assertEquals(200, message.getOrderQty());
        assertEquals(300.75, message.getPriceAsDecimal(), 0.01);
        assertEquals(200, message.getLastQty());
        assertEquals(300.75, message.getLastPxAsDecimal(), 0.01);
        assertTrue(message.getTransactTime() > 0);
    }

    @Test
    void testCreateAcknowledgmentFromNewOrder() throws MessageEncodingException {
        NewOrderSingleMessage newOrder = new NewOrderSingleMessage();
        newOrder.setClOrdID("ORDER456");
        newOrder.setSymbol("GOOGL");
        newOrder.setSide(SideEnum.BUY);
        newOrder.setOrderQty(50);
        newOrder.setPriceFromDecimal(2500.00);
        newOrder.setOrdType(OrdTypeEnum.LIMIT);
        newOrder.setTimeInForce(TimeInForceEnum.DAY);
        newOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        ExecutionReportMessage ack = ExecutionReportMessage.createAcknowledgment(newOrder);
        
        assertEquals(newOrder.getClOrdID(), ack.getClOrdID());
        assertEquals(newOrder.getSymbol(), ack.getSymbol());
        assertEquals(newOrder.getSide(), ack.getSide());
        assertEquals(newOrder.getOrderQty(), ack.getOrderQty());
        assertEquals(newOrder.getPrice(), ack.getPrice());
        assertEquals(ExecTypeEnum.NEW, ack.getExecType());
        assertEquals(OrdStatusEnum.NEW, ack.getOrdStatus());
        assertEquals(0, ack.getLastQty());
        assertEquals(0, ack.getLastPx());
        
        // Should be able to encode the acknowledgment
        UnsafeBuffer result = encoder.encode(ack);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testCreateFillFromNewOrder() throws MessageEncodingException {
        NewOrderSingleMessage newOrder = new NewOrderSingleMessage();
        newOrder.setClOrdID("ORDER789");
        newOrder.setSymbol("TSLA");
        newOrder.setSide(SideEnum.SELL);
        newOrder.setOrderQty(100);
        newOrder.setPriceFromDecimal(800.50);
        newOrder.setOrdType(OrdTypeEnum.LIMIT);
        newOrder.setTimeInForce(TimeInForceEnum.GTC);
        newOrder.setTransactTime(Instant.now().toEpochMilli() * 1_000_000);

        // Test partial fill
        ExecutionReportMessage partialFill = ExecutionReportMessage.createFill(newOrder, 50, 800.25);
        
        assertEquals(newOrder.getClOrdID(), partialFill.getClOrdID());
        assertEquals(ExecTypeEnum.PARTIAL_FILL, partialFill.getExecType());
        assertEquals(OrdStatusEnum.PARTIALLY_FILLED, partialFill.getOrdStatus());
        assertEquals(50, partialFill.getLastQty());
        assertEquals(800.25, partialFill.getLastPxAsDecimal(), 0.01);
        
        // Test complete fill
        ExecutionReportMessage completeFill = ExecutionReportMessage.createFill(newOrder, 100, 800.75);
        
        assertEquals(ExecTypeEnum.FILL, completeFill.getExecType());
        assertEquals(OrdStatusEnum.FILLED, completeFill.getOrdStatus());
        assertEquals(100, completeFill.getLastQty());
        assertEquals(800.75, completeFill.getLastPxAsDecimal(), 0.01);
        
        // Should be able to encode both fills
        UnsafeBuffer partialResult = encoder.encode(partialFill);
        UnsafeBuffer completeResult = encoder.encode(completeFill);
        
        assertNotNull(partialResult);
        assertNotNull(completeResult);
        assertTrue(partialResult.capacity() > 0);
        assertTrue(completeResult.capacity() > 0);
    }

    @Test
    void testEncodeMultipleMessages() throws MessageEncodingException {
        // Test that encoder can be reused
        UnsafeBuffer result1 = encoder.encode(validMessage);
        
        ExecutionReportMessage message2 = ExecutionReportEncoder.builder()
                .orderID("ORD456")
                .clOrdID("CLORD456")
                .execID("EXEC456")
                .execType(ExecTypeEnum.FILL)
                .ordStatus(OrdStatusEnum.FILLED)
                .symbol("TSLA")
                .side(SideEnum.SELL)
                .orderQty(75)
                .price(800.50)
                .lastQty(75)
                .lastPx(800.50)
                .transactTime(Instant.now().toEpochMilli() * 1_000_000)
                .build();
        
        UnsafeBuffer result2 = encoder.encode(message2);
        
        assertNotNull(result1);
        assertNotNull(result2);
        assertTrue(result1.capacity() > 0);
        assertTrue(result2.capacity() > 0);
    }

    @Test
    void testEncodeWithZeroPrices() throws MessageEncodingException {
        validMessage.setPriceFromDecimal(0.0);
        validMessage.setLastPxFromDecimal(0.0);
        
        // Zero prices should be allowed
        UnsafeBuffer result = encoder.encode(validMessage);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testEncodeWithMaxLengthFields() throws MessageEncodingException {
        validMessage.setOrderID("12345678901234567890"); // Exactly 20 chars
        validMessage.setClOrdID("12345678901234567890"); // Exactly 20 chars
        validMessage.setExecID("12345678901234567890"); // Exactly 20 chars
        validMessage.setSymbol("123456789012"); // Exactly 12 chars
        
        UnsafeBuffer result = encoder.encode(validMessage);
        assertNotNull(result);
        assertTrue(result.capacity() > 0);
    }

    @Test
    void testEncodeAllExecTypes() throws MessageEncodingException {
        ExecTypeEnum[] execTypes = {
            ExecTypeEnum.NEW,
            ExecTypeEnum.PARTIAL_FILL,
            ExecTypeEnum.FILL,
            ExecTypeEnum.CANCELED,
            ExecTypeEnum.REJECTED
        };
        
        for (ExecTypeEnum execType : execTypes) {
            validMessage.setExecType(execType);
            UnsafeBuffer result = encoder.encode(validMessage);
            assertNotNull(result);
            assertTrue(result.capacity() > 0);
        }
    }

    @Test
    void testEncodeAllOrdStatuses() throws MessageEncodingException {
        OrdStatusEnum[] ordStatuses = {
            OrdStatusEnum.NEW,
            OrdStatusEnum.PARTIALLY_FILLED,
            OrdStatusEnum.FILLED,
            OrdStatusEnum.CANCELED,
            OrdStatusEnum.REJECTED
        };
        
        for (OrdStatusEnum ordStatus : ordStatuses) {
            validMessage.setOrdStatus(ordStatus);
            UnsafeBuffer result = encoder.encode(validMessage);
            assertNotNull(result);
            assertTrue(result.capacity() > 0);
        }
    }
}