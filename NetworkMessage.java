package com.mycompany.mavenproject5;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Encapsulates a structured communication packet sent between MyCoin P2P network nodes.
 */
public final class NetworkMessage {

    public enum Type {
        TX_GOSSIP("TX_GP"),      // Broadcasts an unconfirmed transaction payload
        BLOCK_ANNOUNCE("BL_AN"), // Announces a newly solved block hash tip
        GET_CHAIN("GT_CH"),      // Request to query peer's chain height
        CHAIN_REPLAY("CH_RP");   // Streams blocks back to help a lagging peer catch up

        final String commandCode;
        Type(String code) { this.commandCode = code; }

        static Type fromCode(String code) {
            for (Type t : values()) {
                if (t.commandCode.equals(code)) return t;
            }
            throw new IllegalArgumentException("Unknown protocol network code: " + code);
        }
    }

    private final Type type;
    private final byte[] payload;

    public NetworkMessage(Type type, byte[] payload) {
        this.type = Objects.requireNonNull(type, "type");
        this.payload = Objects.requireNonNull(payload, "payload").clone();
    }

    public Type type() { return type; }
    public byte[] payload() { return payload.clone(); }

    /** Writes this message instance out to an active network stream channel. */
    public void writeTo(DataOutputStream out) throws IOException {
        byte[] commandBytes = type.commandCode.getBytes(StandardCharsets.US_ASCII);
        out.write(commandBytes); // 4 bytes
        out.writeInt(payload.length); // 4 bytes
        out.write(payload);
        out.flush();
    }

    /** Parses an incoming message instance from a network stream channel. */
    public static NetworkMessage readFrom(DataInputStream in, int maxPayloadSize) throws IOException {
        byte[] commandBytes = new byte[4];
        in.readFully(commandBytes);
        String code = new String(commandBytes, StandardCharsets.US_ASCII);
        Type type = Type.fromCode(code);

        int length = in.readInt();
        if (length < 0 || length > maxPayloadSize) {
            throw new IOException("Network packet bounds restriction breach: " + length);
        }

        byte[] payload = new byte[length];
        in.readFully(payload);
        return new NetworkMessage(type, payload);
    }
}
