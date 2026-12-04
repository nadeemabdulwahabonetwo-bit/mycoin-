package com.mycompany.mavenproject4;

import java.security.KeyFactory;
import java.security.spec.X509EncodedKeySpec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Tracks available balances across unspent outputs. Verifies spending bounds.
 */
public final class UTXOSet {

    public record ApplyResult(UTXOSet newSet, long fees) {}

    private final Map<String, Transaction.Output> utxos;

    public UTXOSet() { this.utxos = new HashMap<>(); }

    private UTXOSet(Map<String, Transaction.Output> utxos) { this.utxos = utxos; }

    public Optional<Transaction.Output> get(String outpoint) {
        return Optional.ofNullable(utxos.get(outpoint));
    }

    public boolean contains(String outpoint) { return utxos.containsKey(outpoint); }

    public int size() { return utxos.size(); }

    public long balanceOf(String address) {
        if (address == null) return 0;
        long sum = 0;
        for (Transaction.Output o : utxos.values()) {
            if (address.equals(o.address())) sum += o.amount();
        }
        return sum;
    }

    public static String outpoint(String txId, int index) {
        return txId + ":" + index;
    }

    public Map<String, Transaction.Output> snapshot() {
        return Map.copyOf(utxos);
    }

    ApplyResult applyBlock(Block block, long subsidy) {
        Objects.requireNonNull(block, "block");
        if (subsidy < 0) throw new IllegalArgumentException("subsidy < 0");

        Map<String, Transaction.Output> next = new HashMap<>(utxos);
        Set<String> spentThisBlock = new HashSet<>();
        long feesCollected = 0;
        Transaction coinbaseTx = null;

        // Stage 1: Process and accumulate standard transactions
        for (Transaction tx : block.transactions()) {
            if (tx.isCoinbase()) {
                if (coinbaseTx != null) throw new InvalidBlockException("multiple coinbase txs");
                coinbaseTx = tx;
                continue;
            }

            long inSum = 0;
            for (int i = 0; i < tx.inputs().size(); i++) {
                Transaction.Input in = tx.inputs().get(i);
                String key = outpoint(in.prevTxId(), in.outputIndex());
                if (!spentThisBlock.add(key)) {
                    throw new InvalidBlockException("double-spend within block: " + key);
                }
                Transaction.Output prev = next.remove(key);
                if (prev == null) throw new InvalidBlockException("missing UTXO: " + key);

                String signer;
                try {
                    signer = Wallet.deriveAddress(
                        KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(in.publicKey()))
                    );
                } catch (Exception e) {
                    throw new InvalidBlockException("malformed publicKey", e);
                }
                if (!prev.address().equals(signer)) {
                    throw new InvalidBlockException("signer is not output owner: " + key);
                }

                byte[] sighash = tx.sighash(i);
                if (!Wallet.verify(in.publicKey(), sighash, in.signature())) {
                    throw new InvalidBlockException("bad signature for input " + i);
                }

                inSum = Math.addExact(inSum, prev.amount());
            }

            long outSum = 0;
            for (Transaction.Output o : tx.outputs()) outSum = Math.addExact(outSum, o.amount());
            if (inSum < outSum) {
                throw new InvalidBlockException("inflation: in=" + inSum + " out=" + outSum);
            }
            feesCollected = Math.addExact(feesCollected, inSum - outSum);
            addOutputs(next, tx);
        }

        // Stage 2: Validate single coinbase transaction against total allowed rewards
        if (coinbaseTx == null) {
            throw new InvalidBlockException("block lacks a coinbase transaction");
        }
        
        long coinbaseOutSum = 0;
        for (Transaction.Output o : coinbaseTx.outputs()) {
            coinbaseOutSum = Math.addExact(coinbaseOutSum, o.amount());
        }
        long cap = Math.addExact(subsidy, feesCollected);
        if (coinbaseOutSum > cap) {
            throw new InvalidBlockException("coinbase over-mints: out=" + coinbaseOutSum + " cap=" + cap);
        }
        addOutputs(next, coinbaseTx);

        return new ApplyResult(new UTXOSet(next), feesCollected);
    }

    private static void addOutputs(Map<String, Transaction.Output> map, Transaction tx) {
        for (int i = 0; i < tx.outputs().size(); i++) {
            map.put(outpoint(tx.txId(), i), tx.outputs().get(i));
        }
    }

    public static final class InvalidBlockException extends RuntimeException {
        public InvalidBlockException(String msg) { super(msg); }
    }
}
