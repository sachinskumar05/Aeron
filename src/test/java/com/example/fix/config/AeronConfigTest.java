package com.example.fix.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AeronConfigTest {

    private AeronConfig config;

    @BeforeEach
    void setUp() {
        config = new AeronConfig();
    }

    @Test
    void testDefaultConfiguration() {
        assertEquals("aeron:udp?endpoint=224.0.1.1:40456", config.getRequestChannel());
        assertEquals("aeron:udp?endpoint=224.0.1.1:40457", config.getResponseChannel());
        assertEquals(1001, config.getRequestStreamId());
        assertEquals(1002, config.getResponseStreamId());
        assertEquals(10, config.getFragmentLimit());
        assertEquals(1000, config.getIdleTimeoutMs());
    }

    @Test
    void testLoadWithNullPropertiesFile() {
        AeronConfig loadedConfig = AeronConfig.load(null, new String[]{});
        
        // Should load from default application.properties or use defaults
        assertNotNull(loadedConfig.getRequestChannel());
        assertNotNull(loadedConfig.getResponseChannel());
        assertTrue(loadedConfig.getRequestStreamId() > 0);
        assertTrue(loadedConfig.getResponseStreamId() > 0);
        assertTrue(loadedConfig.getFragmentLimit() > 0);
        assertTrue(loadedConfig.getIdleTimeoutMs() > 0);
    }

    @Test
    void testCommandLineOverrides() {
        String[] args = {
            "--request-channel", "aeron:udp?endpoint=localhost:12345",
            "--response-channel", "aeron:udp?endpoint=localhost:12346",
            "--request-stream-id", "2001",
            "--response-stream-id", "2002",
            "--fragment-limit", "20",
            "--idle-timeout", "2000"
        };

        AeronConfig loadedConfig = AeronConfig.load(null, args);

        assertEquals("aeron:udp?endpoint=localhost:12345", loadedConfig.getRequestChannel());
        assertEquals("aeron:udp?endpoint=localhost:12346", loadedConfig.getResponseChannel());
        assertEquals(2001, loadedConfig.getRequestStreamId());
        assertEquals(2002, loadedConfig.getResponseStreamId());
        assertEquals(20, loadedConfig.getFragmentLimit());
        assertEquals(2000, loadedConfig.getIdleTimeoutMs());
    }

    @Test
    void testCommandLineOverridesWithInvalidNumbers() {
        String[] args = {
            "--request-stream-id", "invalid",
            "--fragment-limit", "not-a-number"
        };

        // Should not throw exception and use defaults for invalid values
        AeronConfig loadedConfig = AeronConfig.load(null, args);
        
        assertEquals(1001, loadedConfig.getRequestStreamId()); // default
        assertEquals(10, loadedConfig.getFragmentLimit()); // default
    }

    @Test
    void testValidationWithInvalidValues() {
        config.setRequestChannel("");
        config.setResponseChannel(null);
        config.setRequestStreamId(-1);
        config.setResponseStreamId(0);
        config.setFragmentLimit(-5);
        config.setIdleTimeoutMs(-1000);

        // Load with empty args to trigger validation
        AeronConfig validatedConfig = AeronConfig.load(null, new String[]{});
        
        // After validation, should have valid defaults
        assertNotNull(validatedConfig.getRequestChannel());
        assertFalse(validatedConfig.getRequestChannel().isEmpty());
        assertNotNull(validatedConfig.getResponseChannel());
        assertFalse(validatedConfig.getResponseChannel().isEmpty());
        assertTrue(validatedConfig.getRequestStreamId() > 0);
        assertTrue(validatedConfig.getResponseStreamId() > 0);
        assertTrue(validatedConfig.getFragmentLimit() > 0);
        assertTrue(validatedConfig.getIdleTimeoutMs() > 0);
    }

    @Test
    void testSettersAndGetters() {
        config.setRequestChannel("test-request-channel");
        config.setResponseChannel("test-response-channel");
        config.setRequestStreamId(9999);
        config.setResponseStreamId(9998);
        config.setFragmentLimit(50);
        config.setIdleTimeoutMs(5000);

        assertEquals("test-request-channel", config.getRequestChannel());
        assertEquals("test-response-channel", config.getResponseChannel());
        assertEquals(9999, config.getRequestStreamId());
        assertEquals(9998, config.getResponseStreamId());
        assertEquals(50, config.getFragmentLimit());
        assertEquals(5000, config.getIdleTimeoutMs());
    }

    @Test
    void testToString() {
        String configString = config.toString();
        
        assertTrue(configString.contains("AeronConfig{"));
        assertTrue(configString.contains("requestChannel="));
        assertTrue(configString.contains("responseChannel="));
        assertTrue(configString.contains("requestStreamId="));
        assertTrue(configString.contains("responseStreamId="));
        assertTrue(configString.contains("fragmentLimit="));
        assertTrue(configString.contains("idleTimeoutMs="));
    }

    @Test
    void testLoadNonExistentPropertiesFile() {
        // Should handle non-existent file gracefully
        AeronConfig loadedConfig = AeronConfig.load("non-existent.properties", new String[]{});
        
        // Should use defaults
        assertEquals("aeron:udp?endpoint=224.0.1.1:40456", loadedConfig.getRequestChannel());
        assertEquals("aeron:udp?endpoint=224.0.1.1:40457", loadedConfig.getResponseChannel());
    }

    @Test
    void testPartialCommandLineArgs() {
        String[] args = {
            "--request-channel", "aeron:udp?endpoint=localhost:11111",
            "--fragment-limit", "15"
            // Missing other parameters
        };

        AeronConfig loadedConfig = AeronConfig.load(null, args);

        // Should override specified values
        assertEquals("aeron:udp?endpoint=localhost:11111", loadedConfig.getRequestChannel());
        assertEquals(15, loadedConfig.getFragmentLimit());
        
        // Should keep defaults for unspecified values
        assertEquals("aeron:udp?endpoint=224.0.1.1:40457", loadedConfig.getResponseChannel());
        assertEquals(1001, loadedConfig.getRequestStreamId());
        assertEquals(1002, loadedConfig.getResponseStreamId());
        assertEquals(1000, loadedConfig.getIdleTimeoutMs());
    }

    @Test
    void testOddNumberOfCommandLineArgs() {
        String[] args = {
            "--request-channel", "aeron:udp?endpoint=localhost:11111",
            "--fragment-limit" // Missing value
        };

        // Should handle gracefully without throwing exception
        assertDoesNotThrow(() -> {
            AeronConfig loadedConfig = AeronConfig.load(null, args);
            assertEquals("aeron:udp?endpoint=localhost:11111", loadedConfig.getRequestChannel());
            assertEquals(10, loadedConfig.getFragmentLimit()); // Should remain default
        });
    }
}