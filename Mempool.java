package com.mycompany.mavenproject5;

import java.security.KeyFactory;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A thread-safe transaction staging area (Memory Pool).
 * Validates inbound peer-to-peer transactions against the ledger state,
 * protects against double-spending, and prioritizes transactions by fees for miners.
 */
public final class Mempool {

    // Thread-safe map storing validated unconformed transactions indexed by txId
    private final Map<String, Transaction> txPool = new ConcurrentHashMap<>();
    
    // Tracks outpoints currently claimed by transactions sitting in the mempool
    private final Map<String, String> spentOutpoints = new ConcurrentHashMap<>();

    public Mempool() {}

    // ── Public API ───────────────────────────────────────────────────────

    /**
     * Validates an incoming transaction and adds it to the pool if successful.
     * 
     * @param tx       The transaction to validate and stage.
     * @param utxoSet  The current ledger snapshot to validate inputs against.
     * @return true if accepted into the mempool, false if rejected or already present.
     */
    public boolean add(Transaction tx, UTXOSet utxoSet) {
        if (tx == null || utxoSet == null) return false;
        if (tx.isCoinbase()) return false; // Coinbase transactions cannot enter the mempool; miners mint them directly.
        if (txPool.containsKey(tx.txId())) return false; // Already tracked.

        // 1. Structural dry-run checks
        if (tx.inputs().isEmpty() || tx.outputs().isEmpty()) return false;

        long inSum = 0;
        Map<String, Transaction.Input> localSpentCheck = new HashMap<>();

        // 2. Process and cryptographically assert inputs
        for (int i = 0; i  getMiningTemplate(int maxTxs, UTXOSet utxoSet) {
        if (maxTxs <= 0 || txPool.isEmpty()) return Collections.emptyList();

        List<FeeEntry> prioritizedEntries = new ArrayList<>();

        for (Transaction tx : txPool.values()) {
            long inSum = 0;
            for (Transaction.Input in : tx.inputs()) {
                String key = UTXOSet.outpoint(in.prevTxId(), in.outputIndex());
                inSum += utxoSet.get(key).map(Transaction.Output::amount).orElse(0L);
            }
            long outSum = 0;
            for (Transaction.Output o : tx.outputs()) {
                outSum += o.amount();
            }
            long fee = Math.max(0L, inSum - outSum);
            prioritizedEntries.add(new FeeEntry(tx, fee));
        }

        // Sort by fee descending
        prioritizedEntries.sort((a, b) -> Long.compare(b.fee, a.fee));

        int count = Math.min(maxTxs, prioritizedEntries.size());
        List<Transaction> templateList = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            templateList.add(prioritizedEntries.get(i).tx);
        }

        return templateList;
    }

    /**
     * Clears transactions from the mempool once they have been successfully mined into a block.
     * 
     * @param block The newly accepted block to purge entries for.
     */
    public synchronized void update(Block block) {
        if (block == null) return;
        for (Transaction tx : block.transactions()) {
            txPool.remove(tx.txId());
            for (Transaction.Input in : tx.inputs()) {
                String outpointKey = UTXOSet.outpoint(in.prevTxId(), in.outputIndex());
                spentOutpoints.remove(outpointKey);
            }
        }
    }

    public int size() { return txPool.size(); }

    public synchronized void clear() {
        txPool.clear();
        spentOutpoints.clear();
    }

    // ── Internal Helper Object ───────────────────────────────────────────

    private record FeeEntry(Transaction tx, long fee) {}
}
