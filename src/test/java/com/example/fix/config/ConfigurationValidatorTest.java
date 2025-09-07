package com.example.fix.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationValidatorTest {

    @Test
    void testValidConfiguration() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("aeron:udp?endpoint=224.0.1.1:40456")
                .responseChannel("aeron:udp?endpoint=224.0.1.1:40457")
                .requestStreamId(1001)
                .responseStreamId(1002)
                .fragmentLimit(10)
                .idleTimeoutMs(1000)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.isEmpty());
        assertTrue(ConfigurationValidator.isValid(config));
    }

    @Test
    void testNullConfiguration() {
        List<String> errors = ConfigurationValidator.validate(null);
        assertEquals(1, errors.size());
        assertEquals("Configuration cannot be null", errors.get(0));
        assertFalse(ConfigurationValidator.isValid(null));
    }

    @Test
    void testInvalidChannels() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("invalid-channel")
                .responseChannel("")
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.size() >= 2);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Invalid request channel")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("Invalid response channel")));
    }

    @Test
    void testInvalidStreamIds() {
        AeronConfig config = new AeronConfigBuilder()
                .requestStreamId(-1)
                .responseStreamId(0)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Request stream ID must be positive")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("Response stream ID must be positive")));
    }

    @Test
    void testSameStreamIds() {
        AeronConfig config = new AeronConfigBuilder()
                .requestStreamId(1001)
                .responseStreamId(1001)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Request and response stream IDs must be different")));
    }

    @Test
    void testInvalidFragmentLimit() {
        AeronConfig config = new AeronConfigBuilder()
                .fragmentLimit(-5)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Fragment limit must be positive")));
    }

    @Test
    void testHighFragmentLimit() {
        AeronConfig config = new AeronConfigBuilder()
                .fragmentLimit(1500)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Fragment limit is very high")));
    }

    @Test
    void testNegativeIdleTimeout() {
        AeronConfig config = new AeronConfigBuilder()
                .idleTimeoutMs(-1000)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Idle timeout cannot be negative")));
    }

    @Test
    void testHighIdleTimeout() {
        AeronConfig config = new AeronConfigBuilder()
                .idleTimeoutMs(15000)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("Idle timeout is very high")));
    }

    @Test
    void testValidIPCChannels() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("aeron:ipc")
                .responseChannel("aeron:ipc")
                .requestStreamId(1001)
                .responseStreamId(1002)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        // Should be valid
        assertFalse(errors.stream().anyMatch(e -> e.contains("Invalid") && e.contains("channel")));
    }

    @Test
    void testMixedChannelTypes() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("aeron:ipc")
                .responseChannel("aeron:udp?endpoint=localhost:40457")
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("different transport types")));
    }

    @Test
    void testSameUDPEndpoint() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("aeron:udp?endpoint=localhost:40456")
                .responseChannel("aeron:udp?endpoint=localhost:40456")
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("same UDP endpoint")));
    }

    @Test
    void testIPCWithSameStreamId() {
        AeronConfig config = new AeronConfigBuilder()
                .requestChannel("aeron:ipc")
                .responseChannel("aeron:ipc")
                .requestStreamId(1001)
                .responseStreamId(1001)
                .build();

        List<String> errors = ConfigurationValidator.validate(config);
        assertTrue(errors.stream().anyMatch(e -> e.contains("IPC channels with same stream ID")));
    }

    @Test
    void testRecommendationsForHighValues() {
        AeronConfig config = new AeronConfigBuilder()
                .fragmentLimit(50)
                .idleTimeoutMs(5000)
                .build();

        List<String> recommendations = ConfigurationValidator.getRecommendations(config);
        assertTrue(recommendations.stream().anyMatch(r -> r.contains("reducing fragment limit")));
        assertTrue(recommendations.stream().anyMatch(r -> r.contains("reducing idle timeout")));
    }

    @Test
    void testRecommendationsForLocalhost() {
        AeronConfig config = AeronConfigBuilder.forLocalhost().build();

        List<String> recommendations = ConfigurationValidator.getRecommendations(config);
        assertTrue(recommendations.stream().anyMatch(r -> r.contains("localhost")));
    }

    @Test
    void testRecommendationsForIPC() {
        AeronConfig config = AeronConfigBuilder.forIPC().build();

        List<String> recommendations = ConfigurationValidator.getRecommendations(config);
        assertTrue(recommendations.stream().anyMatch(r -> r.contains("IPC transport")));
    }

    @Test
    void testRecommendationsForConsecutiveStreamIds() {
        AeronConfig config = new AeronConfigBuilder()
                .requestStreamId(1001)
                .responseStreamId(1002)
                .build();

        List<String> recommendations = ConfigurationValidator.getRecommendations(config);
        assertTrue(recommendations.stream().anyMatch(r -> r.contains("consecutive")));
    }

    @Test
    void testRecommendationsForNullConfig() {
        List<String> recommendations = ConfigurationValidator.getRecommendations(null);
        assertTrue(recommendations.isEmpty());
    }
}