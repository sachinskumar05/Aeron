package com.example.fix.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Utility class for validating Aeron configuration parameters.
 */
public class ConfigurationValidator {
    private static final Logger logger = LoggerFactory.getLogger(ConfigurationValidator.class);

    // Pattern for valid Aeron channel URIs
    private static final Pattern AERON_UDP_PATTERN = Pattern.compile("aeron:udp\\?endpoint=[^:]+:\\d+");
    private static final Pattern AERON_IPC_PATTERN = Pattern.compile("aeron:ipc");
    private static final Pattern AERON_MULTICAST_PATTERN = Pattern.compile("aeron:udp\\?endpoint=\\d+\\.\\d+\\.\\d+\\.\\d+:\\d+");

    /**
     * Validates an AeronConfig instance and returns a list of validation errors.
     *
     * @param config the configuration to validate
     * @return list of validation error messages (empty if valid)
     */
    public static List<String> validate(AeronConfig config) {
        List<String> errors = new ArrayList<>();

        if (config == null) {
            errors.add("Configuration cannot be null");
            return errors;
        }

        // Validate request channel
        if (!isValidChannel(config.getRequestChannel())) {
            errors.add("Invalid request channel format: " + config.getRequestChannel());
        }

        // Validate response channel
        if (!isValidChannel(config.getResponseChannel())) {
            errors.add("Invalid response channel format: " + config.getResponseChannel());
        }

        // Validate stream IDs
        if (config.getRequestStreamId() <= 0) {
            errors.add("Request stream ID must be positive: " + config.getRequestStreamId());
        }

        if (config.getResponseStreamId() <= 0) {
            errors.add("Response stream ID must be positive: " + config.getResponseStreamId());
        }

        if (config.getRequestStreamId() == config.getResponseStreamId()) {
            errors.add("Request and response stream IDs must be different to avoid conflicts");
        }

        // Validate fragment limit
        if (config.getFragmentLimit() <= 0) {
            errors.add("Fragment limit must be positive: " + config.getFragmentLimit());
        }

        if (config.getFragmentLimit() > 1000) {
            errors.add("Fragment limit is very high and may impact performance: " + config.getFragmentLimit());
        }

        // Validate idle timeout
        if (config.getIdleTimeoutMs() < 0) {
            errors.add("Idle timeout cannot be negative: " + config.getIdleTimeoutMs());
        }

        // Check for potential performance issues
        if (config.getIdleTimeoutMs() > 10000) {
            errors.add("Idle timeout is very high and may impact responsiveness: " + config.getIdleTimeoutMs() + "ms");
        }

        // Validate channel compatibility
        validateChannelCompatibility(config, errors);

        return errors;
    }

    /**
     * Validates that the configuration is valid and logs any issues.
     *
     * @param config the configuration to validate
     * @return true if configuration is valid, false otherwise
     */
    public static boolean isValid(AeronConfig config) {
        List<String> errors = validate(config);
        
        if (!errors.isEmpty()) {
            logger.error("Configuration validation failed:");
            for (String error : errors) {
                logger.error("  - {}", error);
            }
            return false;
        }
        
        logger.info("Configuration validation passed");
        return true;
    }

    /**
     * Validates a single Aeron channel URI.
     *
     * @param channel the channel URI to validate
     * @return true if valid, false otherwise
     */
    private static boolean isValidChannel(String channel) {
        if (channel == null || channel.trim().isEmpty()) {
            return false;
        }

        String trimmedChannel = channel.trim();
        
        return AERON_UDP_PATTERN.matcher(trimmedChannel).matches() ||
               AERON_IPC_PATTERN.matcher(trimmedChannel).matches() ||
               AERON_MULTICAST_PATTERN.matcher(trimmedChannel).matches();
    }

    /**
     * Validates that request and response channels are compatible.
     */
    private static void validateChannelCompatibility(AeronConfig config, List<String> errors) {
        String requestChannel = config.getRequestChannel();
        String responseChannel = config.getResponseChannel();

        // Check if both channels are the same type (UDP vs IPC)
        boolean requestIsIPC = requestChannel.startsWith("aeron:ipc");
        boolean responseIsIPC = responseChannel.startsWith("aeron:ipc");

        if (requestIsIPC != responseIsIPC) {
            errors.add("Request and response channels use different transport types (UDP vs IPC)");
        }

        // For IPC channels, ensure different stream IDs
        if (requestIsIPC && responseIsIPC) {
            if (config.getRequestStreamId() == config.getResponseStreamId()) {
                errors.add("IPC channels with same stream ID will conflict");
            }
        }

        // Check for same UDP endpoint
        if (!requestIsIPC && !responseIsIPC) {
            if (requestChannel.equals(responseChannel)) {
                errors.add("Request and response channels use the same UDP endpoint");
            }
        }
    }

    /**
     * Provides configuration recommendations based on the current settings.
     *
     * @param config the configuration to analyze
     * @return list of recommendation messages
     */
    public static List<String> getRecommendations(AeronConfig config) {
        List<String> recommendations = new ArrayList<>();

        if (config == null) {
            return recommendations;
        }

        // Performance recommendations
        if (config.getFragmentLimit() > 20) {
            recommendations.add("Consider reducing fragment limit for lower latency (current: " + 
                             config.getFragmentLimit() + ")");
        }

        if (config.getIdleTimeoutMs() > 1000) {
            recommendations.add("Consider reducing idle timeout for better responsiveness (current: " + 
                             config.getIdleTimeoutMs() + "ms)");
        }

        // Network recommendations
        if (config.getRequestChannel().contains("localhost") || config.getResponseChannel().contains("localhost")) {
            recommendations.add("Using localhost - ensure both applications run on the same machine");
        }

        if (config.getRequestChannel().startsWith("aeron:ipc")) {
            recommendations.add("Using IPC transport - excellent for same-machine communication");
        }

        // Stream ID recommendations
        int streamIdDiff = Math.abs(config.getRequestStreamId() - config.getResponseStreamId());
        if (streamIdDiff == 1) {
            recommendations.add("Stream IDs are consecutive - consider using larger gaps to avoid conflicts");
        }

        return recommendations;
    }
}