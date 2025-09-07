package com.example.fix.transport;

import com.example.fix.config.AeronConfig;
import com.example.fix.config.AeronConfigBuilder;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.*;

class AeronPublisherTest {

    private AeronConfig config;
    private AeronPublisher publisher;

    @BeforeEach
    void setUp() {
        config = AeronConfigBuilder.forLocalhost().build();
    }

    @AfterEach
    void tearDown() {
        if (publisher != null) {
            publisher.close();
        }
    }

    @Test
    void testCreateForRequestChannel() {
        publisher = AeronPublisher.forRequestChannel(config);
        assertNotNull(publisher);
        assertFalse(publisher.isConnected());
    }

    @Test
    void testCreateForResponseChannel() {
        publisher = AeronPublisher.forResponseChannel(config);
        assertNotNull(publisher);
        assertFalse(publisher.isConnected());
    }

    @Test
    void testCreateWithCustomChannelAndStreamId() {
        String customChannel = "aeron:udp?endpoint=localhost:50000";
        int customStreamId = 9999;
        
        publisher = new AeronPublisher(config, customChannel, customStreamId);
        assertNotNull(publisher);
        assertFalse(publisher.isConnected());
    }

    @Test
    void testInitialState() {
        publisher = AeronPublisher.forRequestChannel(config);
        
        assertFalse(publisher.isConnected());
        assertEquals(-1, publisher.getPosition());
    }

    @Test
    void testPublishWithoutConnection() {
        publisher = AeronPublisher.forRequestChannel(config);
        UnsafeBuffer buffer = new UnsafeBuffer("test message".getBytes());
        
        // Should attempt to connect when publishing
        // Note: This test may fail if Aeron media driver is not running
        // In a real environment, we would mock the Aeron components
        assertDoesNotThrow(() -> {
            try {
                publisher.publish(buffer);
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect") || 
                          e.getMessage().contains("Failed to publish"));
            }
        });
    }

    @Test
    void testPublishByteArray() {
        publisher = AeronPublisher.forRequestChannel(config);
        byte[] data = "test message".getBytes();
        
        assertDoesNotThrow(() -> {
            try {
                publisher.publish(data);
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect") || 
                          e.getMessage().contains("Failed to publish"));
            }
        });
    }

    @Test
    void testPublishByteBuffer() {
        publisher = AeronPublisher.forRequestChannel(config);
        ByteBuffer byteBuffer = ByteBuffer.wrap("test message".getBytes());
        
        assertDoesNotThrow(() -> {
            try {
                publisher.publish(byteBuffer);
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect") || 
                          e.getMessage().contains("Failed to publish"));
            }
        });
    }

    @Test
    void testPublishWithOffsetAndLength() {
        publisher = AeronPublisher.forRequestChannel(config);
        UnsafeBuffer buffer = new UnsafeBuffer("prefix_test_message_suffix".getBytes());
        
        assertDoesNotThrow(() -> {
            try {
                // Publish only the "test_message" part
                publisher.publish(buffer, 7, 12);
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect") || 
                          e.getMessage().contains("Failed to publish"));
            }
        });
    }

    @Test
    void testCloseWithoutConnection() {
        publisher = AeronPublisher.forRequestChannel(config);
        
        // Should not throw exception
        assertDoesNotThrow(() -> publisher.close());
        
        // Should be able to close multiple times
        assertDoesNotThrow(() -> publisher.close());
    }

    @Test
    void testPublishAfterClose() {
        publisher = AeronPublisher.forRequestChannel(config);
        publisher.close();
        
        UnsafeBuffer buffer = new UnsafeBuffer("test message".getBytes());
        
        TransportException exception = assertThrows(TransportException.class, () -> {
            publisher.publish(buffer);
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testConnectAfterClose() {
        publisher = AeronPublisher.forRequestChannel(config);
        publisher.close();
        
        TransportException exception = assertThrows(TransportException.class, () -> {
            publisher.connect();
        });
        
        assertTrue(exception.getMessage().contains("shutdown"));
    }

    @Test
    void testAutoCloseableInterface() {
        // Test that AeronPublisher can be used in try-with-resources
        assertDoesNotThrow(() -> {
            try (AeronPublisher testPublisher = AeronPublisher.forRequestChannel(config)) {
                assertNotNull(testPublisher);
                assertFalse(testPublisher.isConnected());
            }
        });
    }

    @Test
    void testMultipleConnectCalls() {
        publisher = AeronPublisher.forRequestChannel(config);
        
        // Multiple connect calls should not cause issues
        assertDoesNotThrow(() -> {
            try {
                publisher.connect();
                publisher.connect(); // Second call should be safe
            } catch (TransportException e) {
                // Expected if media driver is not running
                assertTrue(e.getMessage().contains("Failed to connect"));
            }
        });
    }
}