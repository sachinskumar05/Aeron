package com.example.fix.config;

/**
 * Builder pattern for creating AeronConfig instances with fluent API.
 */
public class AeronConfigBuilder {
    private String requestChannel = "aeron:udp?endpoint=224.0.1.1:40456";
    private String responseChannel = "aeron:udp?endpoint=224.0.1.1:40457";
    private int requestStreamId = 1001;
    private int responseStreamId = 1002;
    private int fragmentLimit = 10;
    private long idleTimeoutMs = 1000;

    public AeronConfigBuilder requestChannel(String requestChannel) {
        this.requestChannel = requestChannel;
        return this;
    }

    public AeronConfigBuilder responseChannel(String responseChannel) {
        this.responseChannel = responseChannel;
        return this;
    }

    public AeronConfigBuilder requestStreamId(int requestStreamId) {
        this.requestStreamId = requestStreamId;
        return this;
    }

    public AeronConfigBuilder responseStreamId(int responseStreamId) {
        this.responseStreamId = responseStreamId;
        return this;
    }

    public AeronConfigBuilder fragmentLimit(int fragmentLimit) {
        this.fragmentLimit = fragmentLimit;
        return this;
    }

    public AeronConfigBuilder idleTimeoutMs(long idleTimeoutMs) {
        this.idleTimeoutMs = idleTimeoutMs;
        return this;
    }

    /**
     * Builds the AeronConfig instance with the specified parameters.
     *
     * @return configured AeronConfig instance
     */
    public AeronConfig build() {
        AeronConfig config = new AeronConfig();
        config.setRequestChannel(requestChannel);
        config.setResponseChannel(responseChannel);
        config.setRequestStreamId(requestStreamId);
        config.setResponseStreamId(responseStreamId);
        config.setFragmentLimit(fragmentLimit);
        config.setIdleTimeoutMs(idleTimeoutMs);
        return config;
    }

    /**
     * Creates a builder for localhost development configuration.
     *
     * @return builder configured for localhost
     */
    public static AeronConfigBuilder forLocalhost() {
        return new AeronConfigBuilder()
                .requestChannel("aeron:udp?endpoint=localhost:40456")
                .responseChannel("aeron:udp?endpoint=localhost:40457");
    }

    /**
     * Creates a builder for multicast configuration.
     *
     * @return builder configured for multicast
     */
    public static AeronConfigBuilder forMulticast() {
        return new AeronConfigBuilder()
                .requestChannel("aeron:udp?endpoint=224.0.1.1:40456")
                .responseChannel("aeron:udp?endpoint=224.0.1.1:40457");
    }

    /**
     * Creates a builder for IPC (Inter-Process Communication) configuration.
     *
     * @return builder configured for IPC
     */
    public static AeronConfigBuilder forIPC() {
        return new AeronConfigBuilder()
                .requestChannel("aeron:ipc")
                .responseChannel("aeron:ipc")
                .requestStreamId(1001)
                .responseStreamId(1002);
    }

    /**
     * Creates a builder for high-throughput configuration.
     *
     * @return builder configured for high throughput
     */
    public static AeronConfigBuilder forHighThroughput() {
        return new AeronConfigBuilder()
                .fragmentLimit(50)
                .idleTimeoutMs(100);
    }

    /**
     * Creates a builder for low-latency configuration.
     *
     * @return builder configured for low latency
     */
    public static AeronConfigBuilder forLowLatency() {
        return new AeronConfigBuilder()
                .fragmentLimit(1)
                .idleTimeoutMs(0);
    }
}