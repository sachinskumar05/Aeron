package com.example.fix.transport;

import com.example.fix.config.AeronConfig;
import io.aeron.Aeron;
import io.aeron.Subscription;
import io.aeron.logbuffer.FragmentHandler;
import io.aeron.logbuffer.Header;
import org.agrona.DirectBuffer;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Aeron subscriber for receiving messages with polling and message reception.
 */
public class AeronSubscriber implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(AeronSubscriber.class);
    
    private static final long CONNECTION_TIMEOUT_MS = 5000;
    private static final long POLL_TIMEOUT_MS = 100;
    
    private final AeronConfig config;
    private final String channel;
    private final int streamId;
    
    private Aeron aeron;
    private Subscription subscription;
    private volatile boolean isConnected = false;
    private volatile boolean isShutdown = false;
    private volatile boolean isPolling = false;
    
    private Consumer<MessageData> messageHandler;
    private final AtomicLong messagesReceived = new AtomicLong(0);
    private final AtomicBoolean hasAvailableImage = new AtomicBoolean(false);

    /**
     * Creates an AeronSubscriber for the request channel.
     *
     * @param config Aeron configuration
     * @return AeronSubscriber instance
     */
    public static AeronSubscriber forRequestChannel(AeronConfig config) {
        return new AeronSubscriber(config, config.getRequestChannel(), config.getRequestStreamId());
    }

    /**
     * Creates an AeronSubscriber for the response channel.
     *
     * @param config Aeron configuration
     * @return AeronSubscriber instance
     */
    public static AeronSubscriber forResponseChannel(AeronConfig config) {
        return new AeronSubscriber(config, config.getResponseChannel(), config.getResponseStreamId());
    }

    /**
     * Creates an AeronSubscriber with specified channel and stream ID.
     *
     * @param config Aeron configuration
     * @param channel Aeron channel URI
     * @param streamId Stream ID
     */
    public AeronSubscriber(AeronConfig config, String channel, int streamId) {
        this.config = config;
        this.channel = channel;
        this.streamId = streamId;
        
        logger.info("Created AeronSubscriber for channel: {}, streamId: {}", channel, streamId);
    }

    /**
     * Sets the message handler for processing received messages.
     *
     * @param messageHandler handler function for received messages
     */
    public void setMessageHandler(Consumer<MessageData> messageHandler) {
        this.messageHandler = messageHandler;
    }

    /**
     * Initializes the Aeron connection and subscription.
     *
     * @throws TransportException if connection fails
     */
    public void connect() throws TransportException {
        if (isShutdown) {
            throw new TransportException("Subscriber has been shutdown");
        }

        if (isConnected) {
            logger.debug("Subscriber already connected");
            return;
        }

        logger.info("Connecting AeronSubscriber to channel: {}, streamId: {}", channel, streamId);

        try {
            // Create Aeron context and client
            Aeron.Context context = new Aeron.Context()
                    .errorHandler(this::onError)
                    .availableImageHandler(this::onImageAvailable)
                    .unavailableImageHandler(this::onImageUnavailable);
            
            aeron = Aeron.connect(context);
            logger.debug("Aeron client connected");

            // Create subscription
            subscription = aeron.addSubscription(channel, streamId);
            logger.debug("Subscription created for channel: {}, streamId: {}", channel, streamId);

            // Wait for subscription to be connected
            waitForConnection();
            
            isConnected = true;
            logger.info("AeronSubscriber successfully connected");

        } catch (Exception e) {
            cleanup();
            throw new TransportException("Failed to connect AeronSubscriber: " + e.getMessage(), e);
        }
    }

    /**
     * Polls for messages once and processes them.
     *
     * @return number of messages processed
     * @throws TransportException if polling fails
     */
    public int poll() throws TransportException {
        if (isShutdown) {
            throw new TransportException("Subscriber has been shutdown");
        }

        if (!isConnected) {
            connect();
        }

        try {
            FragmentHandler handler = this::onFragment;
            int fragmentsRead = subscription.poll(handler, config.getFragmentLimit());
            
            if (fragmentsRead > 0) {
                logger.debug("Polled {} fragments", fragmentsRead);
            }
            
            return fragmentsRead;
            
        } catch (Exception e) {
            throw new TransportException("Error during polling: " + e.getMessage(), e);
        }
    }

    /**
     * Starts continuous polling in the current thread.
     * This method blocks until stopPolling() is called or an error occurs.
     *
     * @throws TransportException if polling fails
     */
    public void startPolling() throws TransportException {
        if (isShutdown) {
            throw new TransportException("Subscriber has been shutdown");
        }

        if (isPolling) {
            logger.warn("Polling already started");
            return;
        }

        if (!isConnected) {
            connect();
        }

        logger.info("Starting continuous polling");
        isPolling = true;
        
        try {
            FragmentHandler handler = this::onFragment;
            
            while (isPolling && !isShutdown) {
                int fragmentsRead = subscription.poll(handler, config.getFragmentLimit());
                
                if (fragmentsRead == 0) {
                    // No messages, sleep briefly to avoid busy waiting
                    Thread.sleep(config.getIdleTimeoutMs());
                }
            }
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.info("Polling interrupted");
        } catch (Exception e) {
            throw new TransportException("Error during continuous polling: " + e.getMessage(), e);
        } finally {
            isPolling = false;
            logger.info("Continuous polling stopped");
        }
    }

    /**
     * Stops continuous polling.
     */
    public void stopPolling() {
        logger.info("Stopping continuous polling");
        isPolling = false;
    }

    /**
     * Checks if the subscriber is connected and ready to receive messages.
     *
     * @return true if connected
     */
    public boolean isConnected() {
        return isConnected && subscription != null && subscription.isConnected();
    }

    /**
     * Checks if continuous polling is active.
     *
     * @return true if polling
     */
    public boolean isPolling() {
        return isPolling;
    }

    /**
     * Gets the number of messages received.
     *
     * @return message count
     */
    public long getMessagesReceived() {
        return messagesReceived.get();
    }

    /**
     * Checks if there are available images (publishers connected).
     *
     * @return true if images are available
     */
    public boolean hasAvailableImage() {
        return hasAvailableImage.get();
    }

    /**
     * Gets the subscription channel position.
     *
     * @return subscription position or -1 if not connected
     */
    public long getPosition() {
        return subscription != null ? subscription.imageCount() : -1;
    }

    /**
     * Waits for the subscription to be connected.
     */
    private void waitForConnection() throws TransportException {
        long startTime = System.currentTimeMillis();
        
        while (!subscription.isConnected()) {
            if (System.currentTimeMillis() - startTime > CONNECTION_TIMEOUT_MS) {
                throw new TransportException("Subscription connection timeout after " + CONNECTION_TIMEOUT_MS + "ms");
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
     * Fragment handler for processing received messages.
     */
    private void onFragment(DirectBuffer buffer, int offset, int length, Header header) {
        try {
            messagesReceived.incrementAndGet();
            
            // Create a copy of the message data
            byte[] messageBytes = new byte[length];
            buffer.getBytes(offset, messageBytes);
            
            MessageData messageData = new MessageData(
                messageBytes,
                header.sessionId(),
                header.streamId(),
                header.position()
            );
            
            logger.debug("Received message: length={}, sessionId={}, streamId={}, position={}", 
                        length, header.sessionId(), header.streamId(), header.position());
            
            // Call the message handler if set
            if (messageHandler != null) {
                messageHandler.accept(messageData);
            } else {
                logger.warn("No message handler set, message ignored");
            }
            
        } catch (Exception e) {
            logger.error("Error processing received message: {}", e.getMessage(), e);
        }
    }

    /**
     * Called when an image becomes available.
     */
    private void onImageAvailable(io.aeron.Image image) {
        logger.info("Image available: sessionId={}, streamId={}", image.sessionId(), streamId);
        hasAvailableImage.set(true);
    }

    /**
     * Called when an image becomes unavailable.
     */
    private void onImageUnavailable(io.aeron.Image image) {
        logger.info("Image unavailable: sessionId={}, streamId={}", image.sessionId(), streamId);
        hasAvailableImage.set(subscription.imageCount() > 0);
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
        if (subscription != null) {
            try {
                subscription.close();
            } catch (Exception e) {
                logger.warn("Error closing subscription: {}", e.getMessage());
            }
            subscription = null;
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
        hasAvailableImage.set(false);
    }

    /**
     * Closes the subscriber and releases all resources.
     */
    @Override
    public void close() {
        if (isShutdown) {
            return;
        }
        
        logger.info("Shutting down AeronSubscriber");
        isShutdown = true;
        isPolling = false;
        cleanup();
        logger.info("AeronSubscriber shutdown complete");
    }

    /**
     * Data class for received messages.
     */
    public static class MessageData {
        private final byte[] data;
        private final int sessionId;
        private final int streamId;
        private final long position;

        public MessageData(byte[] data, int sessionId, int streamId, long position) {
            this.data = data.clone(); // Defensive copy
            this.sessionId = sessionId;
            this.streamId = streamId;
            this.position = position;
        }

        public byte[] getData() {
            return data.clone(); // Defensive copy
        }

        public UnsafeBuffer getBuffer() {
            return new UnsafeBuffer(data);
        }

        public int getSessionId() {
            return sessionId;
        }

        public int getStreamId() {
            return streamId;
        }

        public long getPosition() {
            return position;
        }

        public int getLength() {
            return data.length;
        }

        @Override
        public String toString() {
            return "MessageData{" +
                    "length=" + data.length +
                    ", sessionId=" + sessionId +
                    ", streamId=" + streamId +
                    ", position=" + position +
                    '}';
        }
    }
}