package com.mycompany.mavenproject4;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Saves and re-loads blockchain files out to system storage files.
 */
public final class BlockchainStorage {

    private static final byte[] MAGIC = "MYCOINCHAIN\0".getBytes(StandardCharsets.US_ASCII);
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_BLOCK_COUNT = 10_000_000;
    private static final int MAX_TX_PER_BLOCK = 1_000_000;
    private static final int MAX_INPUTS_PER_TX = 100_000;
    private static final int MAX_OUTPUTS_PER_TX = 100_000;
    private static final int MAX_VAR_FIELD_LEN = 10 * 1024 * 1024;   

    private final Path dataDir;
    private final Path chainFile;

    public BlockchainStorage(String directory) throws IOException {
        this.dataDir = Paths.get(directory).toAbsolutePath();
        Files.createDirectories(dataDir);
        this.chainFile = dataDir.resolve("chain.bin");
    }

    public void save(Blockchain blockchain) throws IOException {
        List<Block> snapshot = blockchain.snapshot();
        Path tmp = Files.createTempFile(dataDir, "chain", ".tmp");
        try {
            try (OutputStream os = Files.newOutputStream(tmp)) {
                writeChain(os, snapshot);
            }
            try {
                Files.move(tmp, chainFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicFailed) {
                Files.move(tmp, chainFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public Blockchain load() throws IOException {
        if (!Files.exists(chainFile)) throw new IOException("chain file not found: " + chainFile);
        List<Block> blocks;
        try (InputStream is = Files.newInputStream(chainFile)) {
            blocks = readChain(is);
        }
        return Blockchain.replayAndValidate(blocks);
    }

    public boolean exists() { return Files.exists(chainFile); }

    private static void writeChain(OutputStream os, List<Block> chain) throws IOException {
        if (chain.size() > MAX_BLOCK_COUNT) throw new IOException("chain too large: " + chain.size());
        try (DataOutputStream out = new DataOutputStream(os)) {
            out.write(MAGIC);
            out.writeInt(FORMAT_VERSION);
            out.writeInt(chain.size());
            for (Block b : chain) writeBlock(out, b);
        }
    }

    private static void writeBlock(DataOutputStream out, Block b) throws IOException {
        out.write(b.serializeHeader());               
        out.writeInt(b.transactions().size());
        for (Transaction tx : b.transactions()) writeTransaction(out, tx);
    }

    private static void writeTransaction(DataOutputStream out, Transaction tx) throws IOException {
        out.writeInt(tx.inputs().size());
        for (Transaction.Input in : tx.inputs()) {
            out.write(CryptoUtils.hexToBytes(in.prevTxId()));   
            out.writeInt(in.outputIndex());
            writeVarBytes(out, in.signature());
            writeVarBytes(out, in.publicKey());
        }
        out.writeInt(tx.outputs().size());
        for (Transaction.Output o : tx.outputs()) {
            out.writeLong(o.amount());
            writeVarBytes(out, o.address().getBytes(StandardCharsets.UTF_8));
        }
        out.writeLong(tx.lockTime());
    }

    private static void writeVarBytes(DataOutputStream out, byte[] bytes) throws IOException {
        if (bytes.length > MAX_VAR_FIELD_LEN) throw new IOException("field too large: " + bytes.length);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static List<Block> readChain(InputStream is) throws IOException {
        try (DataInputStream in = new DataInputStream(is)) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) throw new IOException("bad magic");
            if (in.readInt() != FORMAT_VERSION) throw new IOException("unsupported format version");
            
            int count = readBoundedInt(in, "block count", MAX_BLOCK_COUNT);
            List<Block> blocks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) blocks.add(readBlock(in));
            return blocks;
        } catch (EOFException e) {
            throw new IOException("chain file is truncated", e);
        }
    }

    private static Block readBlock(DataInputStream in) throws IOException {
        byte[] header = new byte[96];
        in.readFully(header);
        
        ByteBuffer buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int version = buf.getInt();
        if (version != Block.VERSION) throw new IOException("Unsupported block version");
        
        byte[] prevHashBytes = new byte[32];
        buf.get(prevHashBytes);
        String previousHash = CryptoUtils.bytesToHex(prevHashBytes);
        
        byte[] expectedMerkleRootBytes = new byte[32];
        buf.get(expectedMerkleRootBytes);
        String expectedMerkleRoot = CryptoUtils.bytesToHex(expectedMerkleRootBytes);
        
        long timestamp = buf.getLong();
        long difficultyTarget = buf.getLong();
        long nonce = buf.getLong();
        int citySeed = buf.getInt();

        int txCount = readBoundedInt(in, "tx count in block", MAX_TX_PER_BLOCK);
        List<Transaction> transactions = new ArrayList<>(txCount);
        for (int i = 0; i < txCount; i++) transactions.add(readTransaction(in));

        Block block = Block.seal(previousHash, timestamp, difficultyTarget, nonce, citySeed, transactions);
        if (!block.merkleRoot().equals(expectedMerkleRoot)) throw new IOException("Merkle root mismatch");
        return block;
    }

    private static Transaction readTransaction(DataInputStream in) throws IOException {
        int inCount = in.readInt();
        if (inCount < 0 || inCount > MAX_INPUTS_PER_TX) throw new IOException("Invalid input count");
        
        List<Transaction.Input> inputs = new ArrayList<>(inCount);
        for (int i = 0; i < inCount; i++) {
            byte[] prevTxIdBytes = new byte[32];
            in.readFully(prevTxIdBytes);
            String prevTxId = CryptoUtils.bytesToHex(prevTxIdBytes);
            int index = in.readInt();
            byte[] sig = readVarBytes(in);
            byte[] pub = readVarBytes(in);
            inputs.add(new Transaction.Input(prevTxId, index, sig, pub));
        }
        
        int outCount = readBoundedInt(in, "output count", MAX_OUTPUTS_PER_TX);
        List<Transaction.Output> outputs = new ArrayList<>(outCount);
        for (int i = 0; i < outCount; i++) {
            long amt = in.readLong();
            String addr = new String(readVarBytes(in), StandardCharsets.UTF_8);
            outputs.add(new Transaction.Output(amt, addr));
        }
        
        long lock = in.readLong();
        return inputs.isEmpty() ? Transaction.coinbase(outputs.get(0).address(), outputs.get(0).amount()) : Transaction.create(inputs, outputs, lock);
    }

    private static byte[] readVarBytes(DataInputStream in) throws IOException {
        int len = readBoundedInt(in, "field len", MAX_VAR_FIELD_LEN);
        byte[] bytes = new byte[len];
        in.readFully(bytes);
        return bytes;
    }

    private static int readBoundedInt(DataInputStream in, String label, int max) throws IOException {
        int val = in.readInt();
        if (val < 0 || val > max) throw new IOException("Invalid " + label + ": " + val);
        return val;
    }
}
