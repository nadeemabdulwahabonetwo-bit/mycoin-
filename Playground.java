package com.mycompany.mavenproject4;

import java.util.List;

/**
 * Sandboxed, standalone runtime testing harness verifying consensus and arithmetic rules.
 */
public final class Playground {

    public static void main(String[] args) {
        System.out.println("=== Starting MyCoin Playground Dry-Run ===");
        
        Wallet miner = new Wallet();
        Transaction cb0 = Transaction.coinbase(miner.address(), Blockchain.SUBSIDY);
        Block genesis = Block.seal(Block.ZERO_HASH, System.currentTimeMillis(), 1, 0, 0, List.of(cb0));

        MiningEngine.MiningResult g = MiningEngine.mineDeterministic(genesis, 5_000_000);
        require(g.success(), "genesis mining failed");
        
        Blockchain bc = new Blockchain();
        bc.addGenesis(g.mined());
        System.out.println("Genesis accepted. Miner balance: " + bc.balanceOf(miner.address()) + " coins.");

        Wallet alice = new Wallet();
        String cbTxId = g.mined().transactions().get(0).txId();

        byte[] dummySig = new byte[64]; 
        Transaction.Input dummy = new Transaction.Input(cbTxId, 0, dummySig, miner.publicKeyBytes());
            
        List<Transaction.Output> outputs = List.of(
            new Transaction.Output(30L, alice.address()),
            new Transaction.Output(20L, miner.address())
        );
        
        Transaction template = Transaction.create(List.of(dummy), outputs, 0L);
        byte[] sig = miner.sign(template.sighash(0));
        
        Transaction pay = Transaction.create(
            List.of(new Transaction.Input(cbTxId, 0, sig, miner.publicKeyBytes())), outputs, 0L
        );

        Transaction cb1 = Transaction.coinbase(miner.address(), Blockchain.SUBSIDY);
        Block payTemplate = Block.seal(bc.latest().hash(), System.currentTimeMillis(), 1, 0, 0, List.of(cb1, pay));
            
        System.out.println("Mining Payment Block...");
        MiningEngine.MiningResult m = MiningEngine.mine(payTemplate, 5_000_000);
        require(m.success(), "payment block mining failed");

        Blockchain.AddResult r = bc.addBlock(m.mined());
        require(r.accepted(), "addBlock rejected: " + r.reason());
        
        System.out.println("Payment block accepted. Hash: " + m.mined().hash());
        System.out.println("Miner balance: " + bc.balanceOf(miner.address()) + " coins.");
        System.out.println("Alice balance: " + bc.balanceOf(alice.address()) + " coins.");

        Blockchain replayed = Blockchain.replayAndValidate(bc.snapshot());
        require(replayed.latest().hash().equals(bc.latest().hash()), "replay mismatch");
        System.out.println("Replay validation successful. Chain height = " + replayed.height());
    }

    private static void require(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException(msg);
    }

    private Playground() {}
}
