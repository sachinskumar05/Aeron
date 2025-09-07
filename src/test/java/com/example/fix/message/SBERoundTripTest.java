package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive round-trip tests for SBE encoding and decoding.
 */
public class SBERoundTripTest {
    private static final Logger logger = LoggerFactory.getLogger(SBERoundTripTest.class);

    private final NewOrderSingleEncoder encoder = new NewOrderSingleEncoder();
    private final NewOrderSingleDecoder decoder = new NewOrderSingleDecoder();

    @Test
    void testNewOrderSingleRoundTrip() throws Exception {
        // Create test message
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("TEST123");
        originalMessage.setSymbol("AAPL");
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(100);
        originalMessage.setPrice(15025); // $150.25
        originalMessage.setOrdType(OrdTypeEnum.LIMIT);
        originalMessage.setTimeInForce(TimeInForceEnum.DAY);
        originalMessage.setTransactTime(System.currentTimeMillis() * 1_000_000);

        // Encode message
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        assertNotNull(encodedBuffer);
        assertTrue(encodedBuffer.capacity() > 0);

        logger.info("Encoded message length: {}", encodedBuffer.capacity());

        // Decode message
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);
        assertNotNull(decodedMessage);

        // Verify all fields match
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());

        logger.info("Round-trip test passed for NewOrderSingle: clOrdID={}, symbol={}", 
                   decodedMessage.getClOrdID(), decodedMessage.getSymbol());
    }

    @Test
    void testNewOrderSingleRoundTripWithMaxLengthStrings() throws Exception {
        // Create test message with maximum length strings
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("12345678901234567890"); // 20 chars (max)
        originalMessage.setSymbol("ABCDEFGHIJKL"); // 12 chars (max)
        originalMessage.setSide(SideEnum.SELL);
        originalMessage.setOrderQty(999999);
        originalMessage.setPrice(999999999); // $99,999.9999
        originalMessage.setOrdType(OrdTypeEnum.MARKET);
        originalMessage.setTimeInForce(TimeInForceEnum.IOC);
        originalMessage.setTransactTime(System.currentTimeMillis() * 1_000_000);

        // Encode message
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        assertNotNull(encodedBuffer);

        // Decode message
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);
        assertNotNull(decodedMessage);

        // Verify all fields match
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());

        logger.info("Round-trip test passed for NewOrderSingle with max strings: clOrdID={}, symbol={}", 
                   decodedMessage.getClOrdID(), decodedMessage.getSymbol());
    }

    @Test
    void testNewOrderSingleRoundTripWithMinLengthStrings() throws Exception {
        // Create test message with minimum length strings
        NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
        originalMessage.setClOrdID("1"); // 1 char (min)
        originalMessage.setSymbol("A"); // 1 char (min)
        originalMessage.setSide(SideEnum.BUY);
        originalMessage.setOrderQty(1);
        originalMessage.setPrice(1); // $0.0001
        originalMessage.setOrdType(OrdTypeEnum.STOP);
        originalMessage.setTimeInForce(TimeInForceEnum.GTC);
        originalMessage.setTransactTime(System.currentTimeMillis() * 1_000_000);

        // Encode message
        UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
        assertNotNull(encodedBuffer);

        // Decode message
        NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);
        assertNotNull(decodedMessage);

        // Verify all fields match
        assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID());
        assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol());
        assertEquals(originalMessage.getSide(), decodedMessage.getSide());
        assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty());
        assertEquals(originalMessage.getPrice(), decodedMessage.getPrice());
        assertEquals(originalMessage.getOrdType(), decodedMessage.getOrdType());
        assertEquals(originalMessage.getTimeInForce(), decodedMessage.getTimeInForce());
        assertEquals(originalMessage.getTransactTime(), decodedMessage.getTransactTime());

        logger.info("Round-trip test passed for NewOrderSingle with min strings: clOrdID={}, symbol={}", 
                   decodedMessage.getClOrdID(), decodedMessage.getSymbol());
    }

    @Test
    void testMultipleMessagesRoundTrip() throws Exception {
        // Test multiple different messages to ensure no state leakage
        String[] clOrdIDs = {"ORDER1", "ORDER2", "ORDER3", "ORDER4"};
        String[] symbols = {"MSFT", "GOOGL", "TSLA", "AMZN"};
        SideEnum[] sides = {SideEnum.BUY, SideEnum.SELL, SideEnum.BUY, SideEnum.SELL};
        
        for (int i = 0; i < clOrdIDs.length; i++) {
            NewOrderSingleMessage originalMessage = new NewOrderSingleMessage();
            originalMessage.setClOrdID(clOrdIDs[i]);
            originalMessage.setSymbol(symbols[i]);
            originalMessage.setSide(sides[i]);
            originalMessage.setOrderQty(100 * (i + 1));
            originalMessage.setPrice(10000 + (i * 1000)); // Different prices
            originalMessage.setOrdType(OrdTypeEnum.LIMIT);
            originalMessage.setTimeInForce(TimeInForceEnum.DAY);
            originalMessage.setTransactTime(System.currentTimeMillis() * 1_000_000 + i);

            // Encode message
            UnsafeBuffer encodedBuffer = encoder.encode(originalMessage);
            assertNotNull(encodedBuffer);

            // Decode message
            NewOrderSingleMessage decodedMessage = decoder.decode(encodedBuffer);
            assertNotNull(decodedMessage);

            // Verify all fields match
            assertEquals(originalMessage.getClOrdID(), decodedMessage.getClOrdID(), 
                        "ClOrdID mismatch for message " + i);
            assertEquals(originalMessage.getSymbol(), decodedMessage.getSymbol(), 
                        "Symbol mismatch for message " + i);
            assertEquals(originalMessage.getSide(), decodedMessage.getSide(), 
                        "Side mismatch for message " + i);
            assertEquals(originalMessage.getOrderQty(), decodedMessage.getOrderQty(), 
                        "OrderQty mismatch for message " + i);
            assertEquals(originalMessage.getPrice(), decodedMessage.getPrice(), 
                        "Price mismatch for message " + i);

            logger.info("Message {} round-trip passed: clOrdID={}, symbol={}", 
                       i, decodedMessage.getClOrdID(), decodedMessage.getSymbol());
        }
    }
}