# Design Document

## Overview

The Aeron FIX Messaging system implements a high-performance, low-latency messaging solution for FIX protocol communication using Aeron transport and SBE encoding. The system consists of two main applications: a Sender that initiates orders and a Receiver that processes orders and sends acknowledgments.

The architecture leverages Aeron's shared memory and UDP multicast capabilities for minimal latency, while SBE provides efficient binary encoding for FIX messages. The system supports bidirectional communication with proper error handling and configurable transport settings.

## Architecture

```mermaid
graph TB
    subgraph "Sender Application"
        S1[Order Creator]
        S2[SBE Encoder]
        S3[Aeron Publisher]
        S4[Response Handler]
        S5[SBE Decoder]
    end
    
    subgraph "Receiver Application"
        R1[Aeron Subscriber]
        R2[SBE Decoder]
        R3[Order Processor]
        R4[Execution Report Creator]
        R5[SBE Encoder]
        R6[Aeron Publisher]
    end
    
    subgraph "Aeron Media Driver"
        MD[Media Driver Process]
    end
    
    S1 --> S2
    S2 --> S3
    S3 --> MD
    MD --> R1
    R1 --> R2
    R2 --> R3
    R3 --> R4
    R4 --> R5
    R5 --> R6
    R6 --> MD
    MD --> S4
    S4 --> S5
```

## Components and Interfaces

### Core Components

#### 1. SBE Schema Definition
- **Purpose**: Defines the binary message structure for FIX messages
- **Key Messages**: 
  - NewOrderSingle (MsgType=D)
  - ExecutionReport (MsgType=8)
- **Fields**: ClOrdID, Symbol, Side, OrderQty, Price, OrdType, TimeInForce
- **Generated Classes**: Auto-generated Java classes from SBE schema

#### 2. Aeron Transport Layer
- **AeronPublisher**: Handles message publishing with connection management
- **AeronSubscriber**: Manages message subscription and polling
- **Configuration**: Stream IDs, channel URIs, fragment limits
- **Error Handling**: Connection retry logic and resource cleanup

#### 3. Message Processing Components

**OrderSender**
```java
public interface OrderSender {
    void sendNewOrderSingle(NewOrderRequest request);
    void handleExecutionReport(ExecutionReport report);
    void start();
    void shutdown();
}
```

**OrderReceiver**
```java
public interface OrderReceiver {
    void start();
    void shutdown();
    void onNewOrderSingle(NewOrderSingle order);
    void sendExecutionReport(ExecutionReport report);
}
```

#### 4. Message Handlers
- **NewOrderHandler**: Processes incoming New Order Single messages
- **ExecutionReportHandler**: Processes incoming Execution Report messages
- **MessageValidator**: Validates message structure and required fields

### Data Flow

1. **Order Initiation Flow**:
   - Create NewOrderSingle with required FIX fields
   - Encode using SBE NewOrderSingle encoder
   - Publish via Aeron to configured stream
   - Log order details and await acknowledgment

2. **Order Processing Flow**:
   - Poll Aeron subscription for incoming messages
   - Decode SBE message to NewOrderSingle object
   - Validate message fields and business logic
   - Print order details to console
   - Create ExecutionReport response

3. **Acknowledgment Flow**:
   - Encode ExecutionReport using SBE encoder
   - Publish response via Aeron return channel
   - Log acknowledgment details
   - Handle response on sender side

## Data Models

### SBE Message Schemas

#### NewOrderSingle Schema
```xml
<sbe:message name="NewOrderSingle" id="1" description="New Order Single">
    <field name="ClOrdID" id="1" type="string" length="20"/>
    <field name="Symbol" id="2" type="string" length="12"/>
    <field name="Side" id="3" type="char"/>
    <field name="OrderQty" id="4" type="uint64"/>
    <field name="Price" id="5" type="decimal"/>
    <field name="OrdType" id="6" type="char"/>
    <field name="TimeInForce" id="7" type="char"/>
    <field name="TransactTime" id="8" type="uint64"/>
</sbe:message>
```

#### ExecutionReport Schema
```xml
<sbe:message name="ExecutionReport" id="2" description="Execution Report">
    <field name="OrderID" id="1" type="string" length="20"/>
    <field name="ClOrdID" id="2" type="string" length="20"/>
    <field name="ExecID" id="3" type="string" length="20"/>
    <field name="ExecType" id="4" type="char"/>
    <field name="OrdStatus" id="5" type="char"/>
    <field name="Symbol" id="6" type="string" length="12"/>
    <field name="Side" id="7" type="char"/>
    <field name="OrderQty" id="8" type="uint64"/>
    <field name="Price" id="9" type="decimal"/>
    <field name="LastQty" id="10" type="uint64"/>
    <field name="LastPx" id="11" type="decimal"/>
    <field name="TransactTime" id="12" type="uint64"/>
</sbe:message>
```

### Configuration Model
```java
public class AeronConfig {
    private String requestChannel = "aeron:udp?endpoint=224.0.1.1:40456";
    private String responseChannel = "aeron:udp?endpoint=224.0.1.1:40457";
    private int requestStreamId = 1001;
    private int responseStreamId = 1002;
    private int fragmentLimit = 10;
    private long idleTimeoutMs = 1000;
}
```

## Error Handling

### Connection Management
- **Aeron Connection Failures**: Implement exponential backoff retry with maximum attempts
- **Media Driver Issues**: Detect media driver unavailability and provide clear error messages
- **Resource Cleanup**: Ensure proper cleanup of Aeron resources on shutdown

### Message Processing Errors
- **SBE Encoding/Decoding Failures**: Log detailed error information and continue processing
- **Invalid Message Structure**: Validate required fields and reject malformed messages
- **Business Logic Errors**: Handle invalid order parameters gracefully

### Recovery Strategies
- **Connection Recovery**: Automatic reconnection with configurable retry intervals
- **Message Loss Detection**: Implement sequence numbering for message tracking
- **Graceful Degradation**: Continue processing valid messages when encountering errors

## Testing Strategy

### Unit Testing
- **SBE Message Encoding/Decoding**: Test all message types with various field combinations
- **Message Validation**: Test validation logic with valid and invalid messages
- **Configuration Loading**: Test configuration parsing and default value handling
- **Error Handling**: Test error scenarios and recovery mechanisms

### Integration Testing
- **Aeron Communication**: Test end-to-end message flow between sender and receiver
- **Message Round-trip**: Verify complete order-to-acknowledgment cycle
- **Performance Testing**: Measure latency and throughput under load
- **Error Scenarios**: Test behavior during connection failures and recovery

### Test Data
- **Sample Orders**: Create representative FIX orders for testing
- **Edge Cases**: Test with boundary values and unusual field combinations
- **Load Testing**: Generate high-volume message streams for performance validation

### Testing Tools
- **JUnit 5**: Primary testing framework
- **Mockito**: For mocking Aeron components during unit tests
- **TestContainers**: For integration testing with isolated environments
- **JMH**: For micro-benchmarking critical performance paths