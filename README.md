# Aeron FIX Messaging System

A high-performance FIX protocol messaging system using Aeron transport and SBE (Simple Binary Encoding) for message serialization.

## Prerequisites

- Java 11 or higher
- Maven 3.6 or higher
- Aeron Media Driver (included in dependencies)

## Building the Project

### 1. Generate SBE Classes

The project uses SBE to generate Java classes from the XML schema. Run the following command to generate the classes:

```bash
mvn clean generate-sources
```

This will:
- Parse the `src/main/resources/fix-messages.xml` schema file
- Generate Java encoder/decoder classes in `target/generated-sources/sbe`
- Add the generated sources to the compilation classpath

### 2. Compile the Project

```bash
mvn compile
```

### 3. Run Tests

```bash
mvn test
```

## SBE Schema

The project defines two main FIX messages in `src/main/resources/fix-messages.xml`:

### NewOrderSingle (MsgType=D)
- ClOrdID: Client Order ID
- Symbol: Instrument symbol
- Side: Buy/Sell (1/2)
- OrderQty: Order quantity
- Price: Order price (4 decimal places)
- OrdType: Order type (Market/Limit/Stop/StopLimit)
- TimeInForce: Time in force (Day/GTC/IOC/FOK)
- TransactTime: Transaction timestamp

### ExecutionReport (MsgType=8)
- OrderID: Order ID
- ClOrdID: Client Order ID (from original order)
- ExecID: Execution ID
- ExecType: Execution type
- OrdStatus: Order status
- Symbol: Instrument symbol
- Side: Buy/Sell
- OrderQty: Order quantity
- Price: Order price
- LastQty: Last executed quantity
- LastPx: Last executed price
- TransactTime: Transaction timestamp

## Configuration

The application uses `src/main/resources/application.properties` for configuration:

```properties
# Aeron Configuration
aeron.request.channel=aeron:udp?endpoint=224.0.1.1:40456
aeron.response.channel=aeron:udp?endpoint=224.0.1.1:40457
aeron.request.stream.id=1001
aeron.response.stream.id=1002
aeron.fragment.limit=10
aeron.idle.timeout.ms=1000
```

## Running the Applications

### Start the Receiver
```bash
mvn exec:java -Dexec.mainClass="com.example.fix.ReceiverApplication"
```

### Start the Sender
```bash
mvn exec:java -Dexec.mainClass="com.example.fix.SenderApplication"
```

## Architecture

The system consists of:
- **Sender Application**: Creates and sends NewOrderSingle messages, receives ExecutionReport acknowledgments
- **Receiver Application**: Receives NewOrderSingle messages, processes them, and sends ExecutionReport responses
- **Aeron Transport**: High-performance messaging layer using UDP multicast
- **SBE Encoding**: Binary message encoding for minimal latency

## Development Notes

- The placeholder SBE classes in `src/main/java/com/example/fix/sbe/` will be replaced by the actual generated classes when you run `mvn generate-sources`
- Make sure to run the SBE generation step before compiling the main application code
- The system uses separate Aeron channels for requests and responses to avoid message conflicts