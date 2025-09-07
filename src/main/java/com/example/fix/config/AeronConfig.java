package com.example.fix.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration class for Aeron transport settings.
 * Supports loading from properties files and command line arguments.
 */
public class AeronConfig {
    private static final Logger logger = LoggerFactory.getLogger(AeronConfig.class);

    // Default configuration values
    private static final String DEFAULT_REQUEST_CHANNEL = "aeron:udp?endpoint=224.0.1.1:40456";
    private static final String DEFAULT_RESPONSE_CHANNEL = "aeron:udp?endpoint=224.0.1.1:40457";
    private static final int DEFAULT_REQUEST_STREAM_ID = 1001;
    private static final int DEFAULT_RESPONSE_STREAM_ID = 1002;
    private static final int DEFAULT_FRAGMENT_LIMIT = 10;
    private static final long DEFAULT_IDLE_TIMEOUT_MS = 1000;

    // Configuration properties
    private String requestChannel;
    private String responseChannel;
    private int requestStreamId;
    private int responseStreamId;
    private int fragmentLimit;
    private long idleTimeoutMs;

    /**
     * Creates AeronConfig with default values.
     */
    public AeronConfig() {
        this.requestChannel = DEFAULT_REQUEST_CHANNEL;
        this.responseChannel = DEFAULT_RESPONSE_CHANNEL;
        this.requestStreamId = DEFAULT_REQUEST_STREAM_ID;
        this.responseStreamId = DEFAULT_RESPONSE_STREAM_ID;
        this.fragmentLimit = DEFAULT_FRAGMENT_LIMIT;
        this.idleTimeoutMs = DEFAULT_IDLE_TIMEOUT_MS;
    }

    /**
     * Creates AeronConfig by loading from properties file and applying command line overrides.
     *
     * @param propertiesFile the properties file to load from (can be null)
     * @param args command line arguments
     * @return configured AeronConfig instance
     */
    public static AeronConfig load(String propertiesFile, String[] args) {
        AeronConfig config = new AeronConfig();
        
        // Load from properties file
        if (propertiesFile != null) {
            config.loadFromProperties(propertiesFile);
        } else {
            config.loadFromProperties("application.properties");
        }
        
        // Apply command line overrides
        config.applyCommandLineArgs(args);
        
        // Validate configuration
        config.validate();
        
        logger.info("Aeron configuration loaded: {}", config);
        return config;
    }

    /**
     * Loads configuration from properties file.
     */
    private void loadFromProperties(String propertiesFile) {
        Properties props = new Properties();
        
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(propertiesFile)) {
            if (is != null) {
                props.load(is);
                logger.info("Loaded configuration from {}", propertiesFile);
                
                // Load Aeron properties
                requestChannel = props.getProperty("aeron.request.channel", requestChannel);
                responseChannel = props.getProperty("aeron.response.channel", responseChannel);
                
                String requestStreamIdStr = props.getProperty("aeron.request.stream.id");
                if (requestStreamIdStr != null) {
                    requestStreamId = Integer.parseInt(requestStreamIdStr);
                }
                
                String responseStreamIdStr = props.getProperty("aeron.response.stream.id");
                if (responseStreamIdStr != null) {
                    responseStreamId = Integer.parseInt(responseStreamIdStr);
                }
                
                String fragmentLimitStr = props.getProperty("aeron.fragment.limit");
                if (fragmentLimitStr != null) {
                    fragmentLimit = Integer.parseInt(fragmentLimitStr);
                }
                
                String idleTimeoutStr = props.getProperty("aeron.idle.timeout.ms");
                if (idleTimeoutStr != null) {
                    idleTimeoutMs = Long.parseLong(idleTimeoutStr);
                }
                
            } else {
                logger.warn("Properties file {} not found, using defaults", propertiesFile);
            }
        } catch (IOException e) {
            logger.error("Error loading properties file {}: {}", propertiesFile, e.getMessage());
            logger.info("Using default configuration values");
        } catch (NumberFormatException e) {
            logger.error("Invalid number format in properties file: {}", e.getMessage());
            logger.info("Using default values for invalid properties");
        }
    }

    /**
     * Applies command line argument overrides.
     */
    private void applyCommandLineArgs(String[] args) {
        if (args == null) return;
        
        for (int i = 0; i < args.length - 1; i++) {
            String arg = args[i];
            String value = args[i + 1];
            
            try {
                switch (arg) {
                    case "--request-channel":
                        requestChannel = value;
                        logger.info("Override request channel: {}", value);
                        break;
                    case "--response-channel":
                        responseChannel = value;
                        logger.info("Override response channel: {}", value);
                        break;
                    case "--request-stream-id":
                        requestStreamId = Integer.parseInt(value);
                        logger.info("Override request stream ID: {}", value);
                        break;
                    case "--response-stream-id":
                        responseStreamId = Integer.parseInt(value);
                        logger.info("Override response stream ID: {}", value);
                        break;
                    case "--fragment-limit":
                        fragmentLimit = Integer.parseInt(value);
                        logger.info("Override fragment limit: {}", value);
                        break;
                    case "--idle-timeout":
                        idleTimeoutMs = Long.parseLong(value);
                        logger.info("Override idle timeout: {} ms", value);
                        break;
                }
            } catch (NumberFormatException e) {
                logger.error("Invalid number format for argument {}: {}", arg, value);
            }
        }
    }

    /**
     * Validates the configuration parameters.
     */
    private void validate() {
        if (requestChannel == null || requestChannel.trim().isEmpty()) {
            logger.warn("Invalid request channel, using default: {}", DEFAULT_REQUEST_CHANNEL);
            requestChannel = DEFAULT_REQUEST_CHANNEL;
        }
        
        if (responseChannel == null || responseChannel.trim().isEmpty()) {
            logger.warn("Invalid response channel, using default: {}", DEFAULT_RESPONSE_CHANNEL);
            responseChannel = DEFAULT_RESPONSE_CHANNEL;
        }
        
        if (requestStreamId <= 0) {
            logger.warn("Invalid request stream ID {}, using default: {}", requestStreamId, DEFAULT_REQUEST_STREAM_ID);
            requestStreamId = DEFAULT_REQUEST_STREAM_ID;
        }
        
        if (responseStreamId <= 0) {
            logger.warn("Invalid response stream ID {}, using default: {}", responseStreamId, DEFAULT_RESPONSE_STREAM_ID);
            responseStreamId = DEFAULT_RESPONSE_STREAM_ID;
        }
        
        if (requestStreamId == responseStreamId) {
            logger.warn("Request and response stream IDs are the same ({}), this may cause issues", requestStreamId);
        }
        
        if (fragmentLimit <= 0) {
            logger.warn("Invalid fragment limit {}, using default: {}", fragmentLimit, DEFAULT_FRAGMENT_LIMIT);
            fragmentLimit = DEFAULT_FRAGMENT_LIMIT;
        }
        
        if (idleTimeoutMs <= 0) {
            logger.warn("Invalid idle timeout {}, using default: {}", idleTimeoutMs, DEFAULT_IDLE_TIMEOUT_MS);
            idleTimeoutMs = DEFAULT_IDLE_TIMEOUT_MS;
        }
    }

    // Getters
    public String getRequestChannel() {
        return requestChannel;
    }

    public String getResponseChannel() {
        return responseChannel;
    }

    public int getRequestStreamId() {
        return requestStreamId;
    }

    public int getResponseStreamId() {
        return responseStreamId;
    }

    public int getFragmentLimit() {
        return fragmentLimit;
    }

    public long getIdleTimeoutMs() {
        return idleTimeoutMs;
    }

    // Setters for testing
    public void setRequestChannel(String requestChannel) {
        this.requestChannel = requestChannel;
    }

    public void setResponseChannel(String responseChannel) {
        this.responseChannel = responseChannel;
    }

    public void setRequestStreamId(int requestStreamId) {
        this.requestStreamId = requestStreamId;
    }

    public void setResponseStreamId(int responseStreamId) {
        this.responseStreamId = responseStreamId;
    }

    public void setFragmentLimit(int fragmentLimit) {
        this.fragmentLimit = fragmentLimit;
    }

    public void setIdleTimeoutMs(long idleTimeoutMs) {
        this.idleTimeoutMs = idleTimeoutMs;
    }

    @Override
    public String toString() {
        return "AeronConfig{" +
                "requestChannel='" + requestChannel + '\'' +
                ", responseChannel='" + responseChannel + '\'' +
                ", requestStreamId=" + requestStreamId +
                ", responseStreamId=" + responseStreamId +
                ", fragmentLimit=" + fragmentLimit +
                ", idleTimeoutMs=" + idleTimeoutMs +
                '}';
    }
}