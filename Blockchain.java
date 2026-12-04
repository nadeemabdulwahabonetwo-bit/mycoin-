package com.mycompany.mavenproject4;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Tracks chronological blocks forming the ledger state.
 */
public final class Blockchain {

    public static final long SUBSIDY = 50L;

    private final List<Block> chain = new ArrayList<>();
    private UTXOSet utxoSet = new UTXOSet();

    public synchronized void addGenesis(Block genesis) {
        Objects.requireNonNull(genesis, "genesis");
        if (!chain.isEmpty()) throw new IllegalStateException("genesis already exists");
        if (!genesis.isGenesis()) throw new IllegalArgumentException("genesis previousHash must be 0");
        if (!genesis.hashMatchesHeader()) throw new IllegalArgumentException("hash does not match header");
        if (!genesis.meetsDifficulty()) throw new IllegalArgumentException("difficulty not met");
        
        UTXOSet.ApplyResult r;
        try {
            r = utxoSet.applyBlock(genesis, SUBSIDY);
        } catch (UTXOSet.InvalidBlockException e) {
            throw new IllegalArgumentException("invalid genesis: " + e.getMessage(), e);
        }
        chain.add(genesis);
        utxoSet = r.newSet();
    }

    public synchronized AddResult addBlock(Block candidate) {
        Objects.requireNonNull(candidate, "candidate");
        if (chain.isEmpty()) return AddResult.reject("no genesis");

        Block tip = chain.get(chain.size() - 1);

        if (!tip.hash().equals(candidate.previousHash())) return AddResult.reject("previousHash mismatch");
        if (!candidate.hashMatchesHeader()) return AddResult.reject("hash mismatch");
        if (!candidate.meetsDifficulty()) return AddResult.reject("difficulty mismatch");
        if (!MiningEngine.isCombinatorialValidFromHash(candidate.hash())) return AddResult.reject("city puzzle failed");

        UTXOSet.ApplyResult r;
        try {
            r = utxoSet.applyBlock(candidate, SUBSIDY);
        } catch (UTXOSet.InvalidBlockException e) {
            return AddResult.reject("invalid transactions: " + e.getMessage());
        }

        utxoSet = r.newSet();
        chain.add(candidate);
        return AddResult.accept(candidate.hash(), r.fees());
    }

    public synchronized int height() { return chain.size(); }
    public synchronized boolean isEmpty() { return chain.isEmpty(); }
    public synchronized Block latest() { return chain.get(chain.size() - 1); }
    public synchronized Optional<Block> latestIfPresent() {
        return chain.isEmpty() ? Optional.empty() : Optional.of(chain.get(chain.size() - 1));
    }
    public synchronized List<Block> snapshot() { return List.copyOf(chain); }
    public synchronized UTXOSet utxoSnapshot() { return utxoSet; }
    public synchronized long balanceOf(String address) { return utxoSet.balanceOf(address); }

    public static Blockchain replayAndValidate(List<Block> blocks) {
        Objects.requireNonNull(blocks, "blocks");
        if (blocks.isEmpty()) throw new InvalidChainException("empty chain");
        Blockchain bc = new Blockchain();
        try {
            bc.addGenesis(blocks.get(0));
        } catch (RuntimeException e) {
            throw new InvalidChainException("genesis invalid: " + e.getMessage(), e);
        }
        for (int i = 1; i < blocks.size(); i++) {
            AddResult r = bc.addBlock(blocks.get(i));
            if (!r.accepted()) {
                throw new InvalidChainException("block " + i + " rejected: " + r.reason());
            }
        }
        return bc;
    }

    public record AddResult(boolean accepted, String reason, String hash, long fees) {
        static AddResult accept(String hash, long fees) { return new AddResult(true, "", hash, fees); }
        static AddResult reject(String reason) { return new AddResult(false, reason, "", 0L); }
    }

    public static final class InvalidChainException extends RuntimeException {
        public InvalidChainException(String msg) { super(msg); }
        public InvalidChainException(String msg, Throwable cause) { super(msg, cause); }
    }
}
