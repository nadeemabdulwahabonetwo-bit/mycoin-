package com.mycompany.mavenproject4;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A MyCoin block structure tracking metadata headers and containing transactions.
 */
public final class Block {

    public static final int VERSION = 1;
    public static final int HASH_HEX_LEN = 64;
    public static final String ZERO_HASH = "0".repeat(HASH_HEX_LEN);

    private final int version;
    private final String previousHash;
    private final String merkleRoot;
    private final long timestamp;
    private final long difficultyTarget;   
    private final long nonce;
    private final int citySeed;
    private final List<Transaction> transactions;
    private final String hash;             

    private Block(int version, String previousHash, String merkleRoot, long timestamp,
                  long difficultyTarget, long nonce, int citySeed,
                  List<Transaction> transactions, String hash) {
        this.version = version;
        this.previousHash = previousHash;
        this.merkleRoot = merkleRoot;
        this.timestamp = timestamp;
        this.difficultyTarget = difficultyTarget;
        this.nonce = nonce;
        this.citySeed = citySeed;
        this.transactions = List.copyOf(transactions);
        this.hash = hash;
    }

    public static Block seal(String previousHash, long timestamp, long difficultyTarget,
                             long nonce, int citySeed, List<Transaction> transactions) {
        Objects.requireNonNull(previousHash, "previousHash");
        if (previousHash.length() != HASH_HEX_LEN) {
            throw new IllegalArgumentException("previousHash must be 64 hex chars");
        }
        if (difficultyTarget < 0 || difficultyTarget > HASH_HEX_LEN) {
            throw new IllegalArgumentException("difficultyTarget must be in [0, 64]");
        }
        Objects.requireNonNull(transactions, "transactions");
        List<Transaction> txs = List.copyOf(transactions);

        String merkleRoot = computeMerkleRoot(txs);
        Block unhashed = new Block(VERSION, previousHash, merkleRoot, timestamp,
                                   difficultyTarget, nonce, citySeed, txs, "");
        String hash = CryptoUtils.doubleSha256Hex(unhashed.serializeHeader());
        return new Block(VERSION, previousHash, merkleRoot, timestamp,
                         difficultyTarget, nonce, citySeed, txs, hash);
    }

    public static Block genesis(long timestamp, long difficultyTarget, int citySeed,
                                List<Transaction> transactions) {
        return seal(ZERO_HASH, timestamp, difficultyTarget, 0L, citySeed, transactions);
    }

    public Block withNonceAndSeed(long newNonce, int newCitySeed) {
        return seal(previousHash, timestamp, difficultyTarget, newNonce, newCitySeed, transactions);
    }

    public int version()              { return version; }
    public String previousHash()      { return previousHash; }
    public String merkleRoot()        { return merkleRoot; }
    public long timestamp()           { return timestamp; }
    public long difficultyTarget()    { return difficultyTarget; }
    public long nonce()               { return nonce; }
    public int citySeed()             { return citySeed; }
    public List<Transaction> transactions() { return transactions; }
    public String hash()              { return hash; }
    public boolean isGenesis()        { return previousHash.equals(ZERO_HASH); }

    public boolean meetsDifficulty() {
        if (hash.isEmpty()) throw new IllegalStateException("hash not computed");
        long required = Math.min(difficultyTarget, HASH_HEX_LEN);
        if (required == 0) return true;
        for (int i = 0; i < required; i++) {
            if (hash.charAt(i) != '0') return false;
        }
        return true;
    }

    public boolean hashMatchesHeader() {
        return hash.equals(CryptoUtils.doubleSha256Hex(serializeHeader()));
    }

    public byte[] serializeHeader() {
        ByteBuffer buf = ByteBuffer.allocate(96).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(version);
        buf.put(CryptoUtils.hexToBytes(previousHash));
        buf.put(CryptoUtils.hexToBytes(merkleRoot));
        buf.putLong(timestamp);
        buf.putLong(difficultyTarget);
        buf.putLong(nonce);
        buf.putInt(citySeed);
        return buf.array();
    }

    public static String computeMerkleRoot(List<Transaction> txs) {
        Objects.requireNonNull(txs, "txs");
        if (txs.isEmpty()) return ZERO_HASH;
        List<byte[]> level = new ArrayList<>(txs.size());
        for (Transaction t : txs) level.add(CryptoUtils.hexToBytes(t.txId()));
        while (level.size() > 1) {
            List<byte[]> next = new ArrayList<>((level.size() + 1) / 2);
            for (int i = 0; i < level.size(); i += 2) {
                byte[] left = level.get(i);
                byte[] right = (i + 1 < level.size()) ? level.get(i + 1) : left;
                byte[] pair = new byte[left.length + right.length];
                System.arraycopy(left, 0, pair, 0, left.length);
                System.arraycopy(right, 0, pair, left.length, right.length);
                next.add(CryptoUtils.doubleSha256(pair));
            }
            level = next;
        }
        return CryptoUtils.bytesToHex(level.get(0));
    }

    @Override public String toString() {
        return "Block[" + hash.substring(0, 8) + "..., prev=" + previousHash.substring(0, 8) + "..., txs=" + transactions.size() + "]";
    }

    @Override public boolean equals(Object o) {
        return o instanceof Block b && hash.equals(b.hash);
    }

    @Override public int hashCode() {
        return Objects.hash(hash);
    }
}
