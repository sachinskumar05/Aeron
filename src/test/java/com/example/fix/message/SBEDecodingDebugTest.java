package com.example.fix.message;

import com.example.fix.sbe.*;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Debug test to understand SBE variable-length string encoding/decoding.
 */
public class SBEDecodingDebugTest {
    private static final Logger logger = LoggerFactory.getLogger(SBEDecodingDebugTest.class);

    @Test
    void debugVariableLengthStringEncoding() {
        // Create a simple test message
        String testClOrdID = "TEST123";
        String testSymbol = "AAPL";
        
        // Create encoders
        MessageHeaderEncoder headerEncoder = new MessageHeaderEncoder();
        com.example.fix.sbe.NewOrderSingleEncoder sbeEncoder = new com.example.fix.sbe.NewOrderSingleEncoder();
        UnsafeBuffer buffer = new UnsafeBuffer(ByteBuffer.allocateDirect(1024));
        
        // Encode header
        headerEncoder.wrap(buffer, 0);
        headerEncoder.blockLength(sbeEncoder.sbeBlockLength())
                     .templateId(sbeEncoder.sbeTemplateId())
                     .schemaId(sbeEncoder.sbeSchemaId())
                     .version(sbeEncoder.sbeSchemaVersion());
        
        // Encode message body
        int offset = headerEncoder.encodedLength();
        sbeEncoder.wrap(buffer, offset);
        
        // Debug: Print initial state
        logger.info("=== ENCODING DEBUG ===");
        logger.info("Header length: {}", headerEncoder.encodedLength());
        logger.info("SBE block length: {}", sbeEncoder.sbeBlockLength());
        logger.info("Initial offset: {}", offset);
        
        // Encode ClOrdID using proper SBE pattern
        byte[] clOrdIDBytes = testClOrdID.getBytes(StandardCharsets.UTF_8);
        var clOrdIDEncoder = sbeEncoder.clOrdID();
        logger.info("ClOrdID encoder offset: {}", clOrdIDEncoder.offset());
        logger.info("ClOrdID bytes length: {}", clOrdIDBytes.length);
        
        clOrdIDEncoder.length(clOrdIDBytes.length);
        // Put string data at the current limit (after fixed fields)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), clOrdIDBytes, 0, clOrdIDBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + clOrdIDBytes.length);
        
        // Encode Symbol using proper SBE pattern
        byte[] symbolBytes = testSymbol.getBytes(StandardCharsets.UTF_8);
        var symbolEncoder = sbeEncoder.symbol();
        logger.info("Symbol encoder offset: {}", symbolEncoder.offset());
        logger.info("Symbol bytes length: {}", symbolBytes.length);
        
        symbolEncoder.length(symbolBytes.length);
        // Put string data at the current limit (after ClOrdID data)
        sbeEncoder.buffer().putBytes(sbeEncoder.limit(), symbolBytes, 0, symbolBytes.length);
        sbeEncoder.limit(sbeEncoder.limit() + symbolBytes.length);
        
        // Encode fixed fields
        sbeEncoder.side(SideEnum.BUY)
                 .orderQty(100)
                 .price(15025)
                 .ordType(OrdTypeEnum.LIMIT)
                 .timeInForce(TimeInForceEnum.DAY)
                 .transactTime(System.currentTimeMillis() * 1_000_000);
        
        int totalLength = sbeEncoder.limit();
        logger.info("Total encoded length: {}", totalLength);
        
        // Print buffer contents
        logger.info("=== BUFFER CONTENTS ===");
        for (int i = 0; i < Math.min(totalLength, 100); i++) {
            byte b = buffer.getByte(i);
            logger.info("Buffer[{}] = {} (0x{}) '{}'", i, b, String.format("%02X", b & 0xFF), 
                       (b >= 32 && b <= 126) ? (char)b : '.');
        }
        
        // Now try to decode
        logger.info("=== DECODING DEBUG ===");
        
        MessageHeaderDecoder headerDecoder = new MessageHeaderDecoder();
        com.example.fix.sbe.NewOrderSingleDecoder sbeDecoder = new com.example.fix.sbe.NewOrderSingleDecoder();
        
        // Decode header
        headerDecoder.wrap(buffer, 0);
        logger.info("Decoded template ID: {}", headerDecoder.templateId());
        logger.info("Decoded block length: {}", headerDecoder.blockLength());
        
        // Decode message body
        int decodeOffset = headerDecoder.encodedLength();
        sbeDecoder.wrap(buffer, decodeOffset, headerDecoder.blockLength(), headerDecoder.version());
        
        // Decode ClOrdID using proper SBE pattern
        var clOrdIDDecoder = sbeDecoder.clOrdID();
        long clOrdIDLength = clOrdIDDecoder.length();
        logger.info("Decoded ClOrdID length: {}", clOrdIDLength);
        logger.info("ClOrdID decoder offset: {}", clOrdIDDecoder.offset());
        
        // Variable data starts after the fixed fields
        int variableDataOffset = decodeOffset + headerDecoder.blockLength();
        logger.info("Variable data starts at offset: {}", variableDataOffset);
        
        if (clOrdIDLength > 0) {
            byte[] decodedClOrdIDBytes = new byte[(int)clOrdIDLength];
            // Read string data from after the fixed fields
            sbeDecoder.buffer().getBytes(variableDataOffset, decodedClOrdIDBytes);
            String decodedClOrdID = new String(decodedClOrdIDBytes, StandardCharsets.UTF_8);
            logger.info("Decoded ClOrdID: '{}'", decodedClOrdID);
            
            // Print raw bytes
            logger.info("ClOrdID raw bytes:");
            for (int i = 0; i < decodedClOrdIDBytes.length; i++) {
                byte b = decodedClOrdIDBytes[i];
                logger.info("  [{}] = {} (0x{}) '{}'", i, b, String.format("%02X", b & 0xFF), 
                           (b >= 32 && b <= 126) ? (char)b : '.');
            }
            variableDataOffset += clOrdIDLength;
        }
        
        // Decode Symbol using proper SBE pattern
        var symbolDecoder = sbeDecoder.symbol();
        long symbolLength = symbolDecoder.length();
        logger.info("Decoded Symbol length: {}", symbolLength);
        logger.info("Symbol decoder offset: {}", symbolDecoder.offset());
        
        if (symbolLength > 0) {
            byte[] decodedSymbolBytes = new byte[(int)symbolLength];
            // Read string data from after the ClOrdID data
            sbeDecoder.buffer().getBytes(variableDataOffset, decodedSymbolBytes);
            String decodedSymbol = new String(decodedSymbolBytes, StandardCharsets.UTF_8);
            logger.info("Decoded Symbol: '{}'", decodedSymbol);
            
            // Print raw bytes
            logger.info("Symbol raw bytes:");
            for (int i = 0; i < decodedSymbolBytes.length; i++) {
                byte b = decodedSymbolBytes[i];
                logger.info("  [{}] = {} (0x{}) '{}'", i, b, String.format("%02X", b & 0xFF), 
                           (b >= 32 && b <= 126) ? (char)b : '.');
            }
        }
    }
}