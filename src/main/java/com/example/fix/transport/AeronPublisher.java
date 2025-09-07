package com.example.fix.transport;

import com.example.fix.config.AeronConfig;
import io.aeron.Aeron;
import io.aeron.Publication;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.concurrent.TimeUnit;

/**
 * Aeron publisher for sending messages with connection management and error handling.
 */
public class AeronPublisher implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(AeronPublisher.class);
    
    private static final int MAX_RETRY_ATTEMPTS = 5;
    private static final long RETRY_DELAY_MS = 1000;
    private static final long CONNECTION_TIMEOUT_MS = 5000;
    
    private final AeronConfig config;
    private final String channel;
    private final int streamId;
    
    private Aeron aeron;
    private Publication publication;
    private volatile boolean isConnected = false;
    private volatile boolean isShutdown = false;

    /**
     * Creates an AeronPublisher for the request channel.
     *
     * @param config Aeron configuration
     * @return AeronPublisher instance
     */
    public static AeronPublisher forRequestChannel(AeronConfig config) {
        return new AeronPublisher(config, config.getRequestChannel(), config.getRequestStreamId());
    }

    /**
     * Creates an AeronPublisher for the response channel.
     *
     * @param config Aeron configuration
     * @return AeronPublisher instance
     */
    public static AeronPublisher forResponseChannel(AeronConfig config) {
        return new AeronPublisher(config, config.getResponseChannel(), config.getResponseStreamId());
    }

    /**
     * Creates an AeronPublisher with specified channel and stream ID.
     *
     * @param config Aeron configuration
     * @param channel Aeron channel URI
     * @param streamId Stream ID
     */
    public AeronPublisher(AeronConfig config, String channel, int streamId) {
        this.config = config;
        this.channel = channel;
        this.streamId = streamId;
        
        logger.info("Created AeronPublisher for channel: {}, streamId: {}", channel, streamId);
    }

    /**
     * Initializes the Aeron connection and publication.
     *
     * @throws TransportException if connection fails
     */
    public void connect() throws TransportException {
        if (isShutdown) {
            throw new TransportException("Publisher has been shutdown");
        }

        if (isConnected) {
            logger.debug("Publisher already connected");
            return;
        }

        logger.info("Connecting AeronPublisher to channel: {}, streamId: {}", channel, streamId);

        try {
            // Create Aeron context and client
            Aeron.Context context = new Aeron.Context()
                    .errorHandler(this::onError);
            
            aeron = Aeron.connect(context);
            logger.debug("Aeron client connected");

            // Create publication
            publication = aeron.addPublication(channel, streamId);
            logger.debug("Publication created for channel: {}, streamId: {}", channel, streamId);

            // Wait for publication to be connected
            waitForConnection();
            
            isConnected = true;
            logger.info("AeronPublisher successfully connected");

        } catch (Exception e) {
            cleanup();
            throw new TransportException("Failed to connect AeronPublisher: " + e.getMessage(), e);
        }
    }

    /**
     * Publishes a message with retry logic.
     *
     * @param buffer message buffer to publish
     * @return true if message was published successfully
     * @throws TransportException if publishing fails after retries
     */
    public boolean publish(UnsafeBuffer buffer) throws TransportException {
        return publish(buffer, 0, buffer.capacity());
    }

    /**
     * Publishes a message with retry logic.
     *
     * @param buffer message buffer
     * @param offset offset in buffer
     * @param length length of message
     * @return true if message was published successfully
     * @throws TransportException if publishing fails after retries
     */
    public boolean publish(UnsafeBuffer buffer, int offset, int length) throws TransportException {
        if (isShutdown) {
            throw new TransportException("Publisher has been shutdown");
        }

        if (!isConnected) {
            connect();
        }

        int attempts = 0;
        while (attempts < MAX_RETRY_ATTEMPTS) {
            try {
                long result = publication.offer(buffer, offset, length);
                
                if (result > 0) {
                    logger.debug("Message published successfully, position: {}", result);
                    return true;
                } else if (result == Publication.BACK_PRESSURED) {
                    logger.warn("Publication back pressured, attempt {}/{}", attempts + 1, MAX_RETRY_ATTEMPTS);
                    Thread.sleep(RETRY_DELAY_MS);
                } else if (result == Publication.NOT_CONNECTED) {
                    logger.warn("Publication not connected, attempting reconnection, attempt {}/{}", 
                              attempts + 1, MAX_RETRY_ATTEMPTS);
                    reconnect();
                } else if (result == Publication.ADMIN_ACTION) {
                    logger.warn("Publication admin action, retrying, attempt {}/{}", attempts + 1, MAX_RETRY_ATTEMPTS);
                    Thread.sleep(RETRY_DELAY_MS);
                } else if (result == Publication.CLOSED) {
                    throw new TransportException("Publication is closed");
                } else if (result == Publication.MAX_POSITION_EXCEEDED) {
                    throw new TransportException("Publication max position exceeded");
                } else {
                    logger.warn("Publication offer returned: {}, attempt {}/{}", result, attempts + 1, MAX_RETRY_ATTEMPTS);
                    Thread.sleep(RETRY_DELAY_MS);
                }
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TransportException("Publishing interrupted", e);
            } catch (Exception e) {
                logger.error("Error during publishing attempt {}/{}: {}", attempts + 1, MAX_RETRY_ATTEMPTS, e.getMessage());
                if (attempts == MAX_RETRY_ATTEMPTS - 1) {
                    throw new TransportException("Failed to publish after " + MAX_RETRY_ATTEMPTS + " attempts", e);
                }
            }
            
            attempts++;
        }

        throw new TransportException("Failed to publish message after " + MAX_RETRY_ATTEMPTS + " attempts");
    }

    /**
     * Publishes a byte array message.
     *
     * @param data byte array to publish
     * @return true if message was published successfully
     * @throws TransportException if publishing fails
     */
    public boolean publish(byte[] data) throws TransportException {
        UnsafeBuffer buffer = new UnsafeBuffer(data);
        return publish(buffer);
    }

    /**
     * Publishes a ByteBuffer message.
     *
     * @param byteBuffer ByteBuffer to publish
     * @return true if message was published successfully
     * @throws TransportException if publishing fails
     */
    public boolean publish(ByteBuffer byteBuffer) throws TransportException {
        UnsafeBuffer buffer = new UnsafeBuffer(byteBuffer);
        return publish(buffer);
    }

    /**
     * Checks if the publisher is connected and ready to send messages.
     *
     * @return true if connected
     */
    public boolean isConnected() {
        return isConnected && publication != null && publication.isConnected();
    }

    /**
     * Gets the current publication position.
     *
     * @return publication position or -1 if not connected
     */
    public long getPosition() {
        return publication != null ? publication.position() : -1;
    }

    /**
     * Waits for the publication to be connected.
     */
    private void waitForConnection() throws TransportException {
        long startTime = System.currentTimeMillis();
        
        while (!publication.isConnected()) {
            if (System.currentTimeMillis() - startTime > CONNECTION_TIMEOUT_MS) {
                throw new TransportException("Publication connection timeout after " + CONNECTION_TIMEOUT_MS + "ms");
            }
            
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TransportException("Connection wait interrupted", e);
            }
        }
    }

    /**
     * Attempts to reconnect the publication.
     */
    private void reconnect() throws TransportException {
        logger.info("Attempting to reconnect AeronPublisher");
        
        isConnected = false;
        
        if (publication != null) {
            publication.close();
            publication = null;
        }
        
        try {
            publication = aeron.addPublication(channel, streamId);
            waitForConnection();
            isConnected = true;
            logger.info("AeronPublisher reconnected successfully");
        } catch (Exception e) {
            throw new TransportException("Failed to reconnect: " + e.getMessage(), e);
        }
    }

    /**
     * Error handler for Aeron client.
     */
    private void onError(Throwable throwable) {
        logger.error("Aeron error: {}", throwable.getMessage(), throwable);
        isConnected = false;
    }

    /**
     * Performs cleanup of resources.
     */
    private void cleanup() {
        if (publication != null) {
            try {
                publication.close();
            } catch (Exception e) {
                logger.warn("Error closing publication: {}", e.getMessage());
            }
            publication = null;
        }
        
        if (aeron != null) {
            try {
                aeron.close();
            } catch (Exception e) {
                logger.warn("Error closing Aeron client: {}", e.getMessage());
            }
            aeron = null;
        }
        
        isConnected = false;
    }

    /**
     * Closes the publisher and releases all resources.
     */
    @Override
    public void close() {
        if (isShutdown) {
            return;
        }
        
        logger.info("Shutting down AeronPublisher");
        isShutdown = true;
        cleanup();
        logger.info("AeronPublisher shutdown complete");
    }
}