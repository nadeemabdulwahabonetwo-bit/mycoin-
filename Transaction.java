package com.mycompany.mavenproject4;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * A MyCoin transaction structure. Completely immutable once constructed.
 */
public final class Transaction {

    public static final int TXID_BYTES = 32;
    public static final int SIGHASH_BYTES = 32;

    public record Input(String prevTxId, int outputIndex, byte[] signature, byte[] publicKey) {
        public Input {
            Objects.requireNonNull(prevTxId, "prevTxId");
            if (prevTxId.length() != TXID_BYTES * 2) {
                throw new IllegalArgumentException("prevTxId must be 64 hex chars");
            }
            if (outputIndex < 0) throw new IllegalArgumentException("outputIndex < 0");
            Objects.requireNonNull(signature, "signature");
            Objects.requireNonNull(publicKey, "publicKey");
            signature = signature.clone();
            publicKey = publicKey.clone();
        }

        @Override public byte[] signature() { return signature.clone(); }
        @Override public byte[] publicKey() { return publicKey.clone(); }
    }

    public record Output(long amount, String address) {
        public Output {
            if (amount <= 0) throw new IllegalArgumentException("amount must be > 0");
            Objects.requireNonNull(address, "address");
            if (address.isEmpty()) throw new IllegalArgumentException("address empty");
        }
    }

    private final String txId;
    private final List<Input> inputs;
    private final List<Output> outputs;
    private final long lockTime;

    private Transaction(String txId, List<Input> inputs, List<Output> outputs, long lockTime) {
        this.txId = txId;
        this.inputs = List.copyOf(inputs);
        this.outputs = List.copyOf(outputs);
        this.lockTime = lockTime;
    }

    public static Transaction create(List<Input> inputs, List<Output> outputs, long lockTime) {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputs, "outputs");
        if (inputs.isEmpty()) throw new IllegalArgumentException("use coinbase() for no inputs");
        if (outputs.isEmpty()) throw new IllegalArgumentException("must have at least one output");
        Transaction bare = new Transaction("", inputs, outputs, lockTime);
        String id = CryptoUtils.doubleSha256Hex(bare.canonicalBytes());
        return new Transaction(id, inputs, outputs, lockTime);
    }

    public static Transaction coinbase(String minerAddress, long reward) {
        Objects.requireNonNull(minerAddress, "minerAddress");
        if (reward <= 0) throw new IllegalArgumentException("reward must be > 0");
        List<Input> noInputs = List.of();
        List<Output> outs = List.of(new Output(reward, minerAddress));
        Transaction bare = new Transaction("", noInputs, outs, 0L);
        String id = CryptoUtils.doubleSha256Hex(bare.canonicalBytes());
        return new Transaction(id, noInputs, outs, 0L);
    }

    public String txId()          { return txId; }
    public List<Input> inputs()   { return inputs; }
    public List<Output> outputs() { return outputs; }
    public long lockTime()        { return lockTime; }
    public boolean isCoinbase()   { return inputs.isEmpty(); }

    public byte[] canonicalBytes() {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(128);
            out.write(0x01); // Version byte marker

            writeUInt32(out, inputs.size());
            for (Input in : inputs) {
                byte[] prev = CryptoUtils.hexToBytes(in.prevTxId());
                out.write(prev);
                writeUInt32(out, in.outputIndex());
            }

            writeUInt32(out, outputs.size());
            for (Output o : outputs) {
                writeUInt64(out, o.amount());
                writeVarBytes(out, o.address().getBytes(StandardCharsets.UTF_8));
            }

            writeUInt64(out, lockTime);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("In-memory serialization failed", e);
        }
    }

    public byte[] sighash(int inputIndex) {
        if (inputIndex < 0 || inputIndex >= inputs.size()) {
            throw new IndexOutOfBoundsException("inputIndex " + inputIndex);
        }
        Input in = inputs.get(inputIndex);
        byte[] body = canonicalBytes();
        byte[] outpoint = new byte[TXID_BYTES + 4];
        System.arraycopy(CryptoUtils.hexToBytes(in.prevTxId()), 0, outpoint, 0, TXID_BYTES);
        
        ByteBuffer.wrap(outpoint, TXID_BYTES, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(in.outputIndex());
        
        byte[] combined = new byte[body.length + outpoint.length + 4];
        System.arraycopy(body, 0, combined, 0, body.length);
        System.arraycopy(outpoint, 0, combined, body.length, outpoint.length);
        
        ByteBuffer.wrap(combined, body.length + outpoint.length, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(inputIndex);
        return CryptoUtils.doubleSha256(combined);
    }

    private static void writeUInt32(ByteArrayOutputStream out, int v) {
        out.write(v & 0xff); out.write((v >>> 8) & 0xff);
        out.write((v >>> 16) & 0xff); out.write((v >>> 24) & 0xff);
    }

    private static void writeUInt64(ByteArrayOutputStream out, long v) {
        for (int i = 0; i < 8; i++) out.write((int) ((v >>> (8 * i)) & 0xff));
    }

    private static void writeVarBytes(ByteArrayOutputStream out, byte[] b) {
        writeUInt32(out, b.length);
        out.writeBytes(b);
    }

    @Override public String toString() {
        return "Transaction[" + txId + ", in=" + inputs.size() + ", out=" + outputs.size() + ", coinbase=" + isCoinbase() + "]";
    }
}
