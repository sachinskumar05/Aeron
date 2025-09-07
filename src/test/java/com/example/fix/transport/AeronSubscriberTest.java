package com.example.fix.transport;

import com.example.fix.config.AeronConfig;
import com.example.fix.config.AeronConfigBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AeronSubscriberTest {

    private AeronConfig config;
    private AeronSubscriber subscriber;

    @BeforeEach
    void setUp() {
        config = AeronConfigBuilder.forLocalhost().build();
    }

    @AfterEach
    void tearDown() {
        if (subscriber != null) {
            subscriber.close();
        }
    }

    @Test
    void testCreateForRequestChannel() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        assertNotNull(subscriber);
        assertFalse(subscriber.isConnected());
        assertFalse(subscriber.isPolling());
    }

    @Test
    void testCreateForResponseChannel() {
        subscriber = AeronSubscriber.forResponseChannel(config);
        assertNotNull(subscriber);
        assertFalse(subscriber.isConnected());
        assertFalse(subscriber.isPolling());
    }

    @Test
    void testCreateWithCustomChannelAndStreamId() {
        String customChannel = "aeron:udp?endpoint=localhost:50001";
        int customStreamId = 9998;
        
        subscriber = new AeronSubscriber(config, customChannel, customStreamId);
        assertNotNull(subscriber);
        assertFalse(subscriber.isConnected());
        assertFalse(subscriber.isPolling());
    }

    @Test
    void testInitialState() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        assertFalse(subscriber.isConnected());
        assertFalse(subscriber.isPolling());
        assertEquals(0, subscriber.getMessagesReceived());
        assertFalse(subscriber.hasAvailableImage());
        assertEquals(-1, subscriber.getPosition());
    }

    @Test
    void testSetMessageHandler() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        AtomicReference<AeronSubscriber.MessageData> receivedMessage = new AtomicReference<>();
        
        subscriber.setMessageHandler(receivedMessage::set);
        
        // Handler is set, but we can't easily test it without a running media driver
        assertDoesNotThrow(() -> subscriber.setMessageHandler(msg -> {}));
    }

    @Test
    void testPollWithoutConnection() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        // Should attempt to connect when polling
        assertDoesNotThrow(() -> {
            try {
                int result = subscriber.poll();
                assertEquals(0, result); // No messages expected
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect"));
            }
        });
    }

    @Test
    void testMultiplePollCalls() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        assertDoesNotThrow(() -> {
            try {
                subscriber.poll();
                subscriber.poll(); // Second call should be safe
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect"));
            }
        });
    }

    @Test
    void testStopPollingWithoutStarting() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        // Should not throw exception
        assertDoesNotThrow(() -> subscriber.stopPolling());
        assertFalse(subscriber.isPolling());
    }

    @Test
    void testStartPollingInSeparateThread() throws InterruptedException {
        subscriber = AeronSubscriber.forRequestChannel(config);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch stopLatch = new CountDownLatch(1);
        
        Thread pollingThread = new Thread(() -> {
            try {
                startLatch.countDown();
                subscriber.startPolling();
                stopLatch.countDown();
            } catch (TransportException e) {
                // Expected if media driver is not running
                startLatch.countDown();
                stopLatch.countDown();
            }
        });
        
        pollingThread.start();
        
        // Wait for polling to start
        assertTrue(startLatch.await(1, TimeUnit.SECONDS));
        
        // Stop polling
        subscriber.stopPolling();
        
        // Wait for polling to stop
        assertTrue(stopLatch.await(2, TimeUnit.SECONDS));
        
        pollingThread.join(1000);
        assertFalse(subscriber.isPolling());
    }

    @Test
    void testCloseWithoutConnection() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        // Should not throw exception
        assertDoesNotThrow(() -> subscriber.close());
        
        // Should be able to close multiple times
        assertDoesNotThrow(() -> subscriber.close());
    }

    @Test
    void testPollAfterClose() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        subscriber.close();
        
        TransportException exception = assertThrows(TransportException.class, () -> {
            subscriber.poll();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testStartPollingAfterClose() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        subscriber.close();
        
        TransportException exception = assertThrows(TransportException.class, () -> {
            subscriber.startPolling();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testConnectAfterClose() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        subscriber.close();
        
        TransportException exception = assertThrows(TransportException.class, () -> {
            subscriber.connect();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testAutoCloseableInterface() {
        // Test that AeronSubscriber can be used in try-with-resources
        assertDoesNotThrow(() -> {
            try (AeronSubscriber testSubscriber = AeronSubscriber.forRequestChannel(config)) {
                assertNotNull(testSubscriber);
                assertFalse(testSubscriber.isConnected());
            }
        });
    }

    @Test
    void testMultipleConnectCalls() {
        subscriber = AeronSubscriber.forRequestChannel(config);
        
        // Multiple connect calls should not cause issues
        assertDoesNotThrow(() -> {
            try {
                subscriber.connect();
                subscriber.connect(); // Second call should be safe
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect"));
            }
        });
    }

    @Test
    void testMessageDataClass() {
        byte[] testData = "test message".getBytes();
        int sessionId = 12345;
        int streamId = 1001;
        long position = 67890;
        
        AeronSubscriber.MessageData messageData = new AeronSubscriber.MessageData(
            testData, sessionId, streamId, position
        );
        
        assertArrayEquals(testData, messageData.getData());
        assertEquals(sessionId, messageData.getSessionId());
        assertEquals(streamId, messageData.getStreamId());
        assertEquals(position, messageData.getPosition());
        assertEquals(testData.length, messageData.getLength());
        
        // Test defensive copying
        byte[] retrievedData = messageData.getData();
        retrievedData[0] = 'X'; // Modify retrieved data
        assertNotEquals(retrievedData[0], messageData.getData()[0]); // Original should be unchanged
        
        // Test buffer creation
        assertNotNull(messageData.getBuffer());
        assertEquals(testData.length, messageData.getBuffer().capacity());
        
        // Test toString
        String toString = messageData.toString();
        assertTrue(toString.contains("MessageData"));
        assertTrue(toString.contains("length=" + testData.length));
        assertTrue(toString.contains("sessionId=" + sessionId));
        assertTrue(toString.contains("streamId=" + streamId));
        assertTrue(toString.contains("position=" + position));
    }

    @Test
    void testMessageDataDefensiveCopy() {
        byte[] originalData = "original".getBytes();
        AeronSubscriber.MessageData messageData = new AeronSubscriber.MessageData(
            originalData, 1, 2, 3
        );
        
        // Modify original array
        originalData[0] = 'X';
        
        // MessageData should have its own copy
        assertNotEquals('X', messageData.getData()[0]);
        assertEquals('o', messageData.getData()[0]);
    }
}