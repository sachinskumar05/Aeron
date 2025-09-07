package com.example.fix.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AeronConfigBuilderTest {

    @Test
    void testBasicBuilder() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("test-request")
                .responseChannel("test-response")
                .requestStreamId(5001)
                .responseStreamId(5002)
                .fragmentLimit(25)
                .idleTimeoutMs(3000)
                .build();

        assertEquals("test-request", config.getRequestChannel());
        assertEquals("test-response", config.getResponseChannel());
        assertEquals(5001, config.getRequestStreamId());
        assertEquals(5002, config.getResponseStreamId());
        assertEquals(25, config.getFragmentLimit());
        assertEquals(3000, config.getIdleTimeoutMs());
    }

    @Test
    void testForLocalhost() {
        AeronConfig config = AeronConfigBuilder.forLocalhost().build();

        assertEquals("aeron:udp?endpoint=localhost:40456", config.getRequestChannel());
        assertEquals("aeron:udp?endpoint=localhost:40457", config.getResponseChannel());
        assertEquals(1001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId());
    }

    @Test
    void testForMulticast() {
        AeronConfig config = AeronConfigBuilder.forMulticast().build();

        assertEquals("aeron:udp?endpoint=224.0.1.1:40456", config.getRequestChannel());
        assertEquals("aeron:udp?endpoint=224.0.1.1:40457", config.getResponseChannel());
        assertEquals(1001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId());
    }

    @Test
    void testForIPC() {
        AeronConfig config = AeronConfigBuilder.forIPC().build();

        assertEquals("aeron:ipc", config.getRequestChannel());
        assertEquals("aeron:ipc", config.getResponseChannel());
        assertEquals(1001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId());
    }

    @Test
    void testForHighThroughput() {
        AeronConfig config = AeronConfigBuilder.forHighThroughput().build();

        assertEquals(50, config.getFragmentLimit());
        assertEquals(100, config.getIdleTimeoutMs());
    }

    @Test
    void testForLowLatency() {
        AeronConfig config = AeronConfigBuilder.forLowLatency().build();

        assertEquals(1, config.getFragmentLimit());
        assertEquals(0, config.getIdleTimeoutMs());
    }

    @Test
    void testChainedBuilderMethods() {
        AeronConfig config = AeronConfigBuilder.forLocalhost()
                .fragmentLimit(30)
                .idleTimeoutMs(500)
                .requestStreamId(7001)
                .build();

        // Should combine localhost settings with custom overrides
        assertEquals("aeron:udp?endpoint=localhost:40456", config.getRequestChannel());
        assertEquals("aeron:udp?endpoint=localhost:40457", config.getResponseChannel());
        assertEquals(7001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId()); // default from forLocalhost
        assertEquals(30, config.getFragmentLimit());
        assertEquals(500, config.getIdleTimeoutMs());
    }

    @Test
    void testBuilderWithDefaults() {
        AeronConfig config = new AeronConfigBuilder().build();

        // Should have default values
        assertEquals("aeron:udp?endpoint=224.0.1.1:40456", config.getRequestChannel());
        assertEquals("aeron:udp?endpoint=224.0.1.1:40457", config.getResponseChannel());
        assertEquals(1001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId());
        assertEquals(10, config.getFragmentLimit());
        assertEquals(1000, config.getIdleTimeoutMs());
    }
}