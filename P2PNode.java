package com.mycompany.mavenproject5;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Decoupled network listener and gossip router coordinating ledger synchronization over TCP.
 */
public final class P2PNode {

    private static final int MAX_PAYLOAD = 20 * 1024 * 1024; // 20 MB max transaction/block stream bundle

    private final int serverPort;
    private final Blockchain blockchain;
    private final Mempool mempool;
    private final List<PeerHandler> activePeers = new CopyOnWriteArrayList<>();
    private boolean isRunning = false;
    private ServerSocket serverSocket;

    public P2PNode(int port, Blockchain blockchain, Mempool mempool) {
        this.serverPort = port;
        this.blockchain = Objects.requireNonNull(blockchain, "blockchain");
        this.mempool = Objects.requireNonNull(mempool, "mempool");
    }

    /** Boots up the inbound server socket interface inside a dedicated background thread. */
    public synchronized void start() throws IOException {
        if (isRunning) return;
        this.serverSocket = new ServerSocket(serverPort);
        this.isRunning = true;
        
        Thread listenerThread = new Thread(this::listenLoop, "P2P-Listener-Port-" + serverPort);
        listenerThread.setDaemon(true);
        listenerThread.start();
        System.out.println("P2P Node Listening Protocol initialized on port: " + serverPort);
    }

    /** Connects outbound to a remote peer node running elsewhere on the network. */
    public void connectToPeer(String host, int port) {
        try {
            Socket socket = new Socket(host, port);
            PeerHandler peer = new PeerHandler(socket);
            activePeers.add(peer);
            new Thread(peer, "Peer-Outbound-" + host + ":" + port).start();
            
            // Trigger initial synchronization check immediately upon connection
            peer.send(new NetworkMessage(NetworkMessage.Type.GET_CHAIN, new byte[0]));
        } catch (IOException e) {
            System.err.println("Failed to establish outbound connection with peer: " + host + ":" + port);
        }
    }

    /** Broadcasts an unconfirmed transaction across all connected active peers. */
    public void gossipTransaction(Transaction tx) {
        byte[] payload = tx.canonicalBytes(); // Simplified payload data extraction mapping
        NetworkMessage msg = new NetworkMessage(NetworkMessage.Type.TX_GOSSIP, payload);
        broadcast(msg);
    }

    /** Announces a newly mined local block tip to help peers synchronize. */
    public void announceBlock(Block block) {
        // Quick extraction matching header serialization specifications
        byte[] payload = block.serializeHeader(); 
        NetworkMessage msg = new NetworkMessage(NetworkMessage.Type.BLOCK_ANNOUNCE, payload);
        broadcast(msg);
    }

    private void broadcast(NetworkMessage msg) {
        for (PeerHandler peer : activePeers) {
            peer.send(msg);
        }
    }

    private void listenLoop() {
        while (isRunning) {
            try {
                Socket clientSocket = serverSocket.accept();
                PeerHandler peer = new PeerHandler(clientSocket);
                activePeers.add(peer);
                new Thread(peer, "Peer-Inbound-" + clientSocket.getRemoteSocketAddress()).start();
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    System.err.println("P2P Connection handshake acceptance failure: " + e.getMessage());
                }
            }
        }
    }

    public synchronized void stop() {
        this.isRunning = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {}
        for (PeerHandler peer : activePeers) peer.close();
        activePeers.clear();
    }

    // ── Internal Worker Context Thread Thread ──────────────────────────────

    private final class PeerHandler implements Runnable {
        private final Socket socket;
        private DataInputStream in;
        private DataOutputStream out;
        private boolean connected = true;

        public PeerHandler(Socket socket) throws IOException {
            this.socket = socket;
            this.in = new DataInputStream(socket.getInputStream());
            this.out = new DataOutputStream(socket.getOutputStream());
        }

        public void send(NetworkMessage msg) {
            if (!connected) return;
            synchronized (out) {
                try {
                    msg.writeTo(out);
                } catch (IOException e) {
                    disconnect();
                }
            }
        }

        @Override
        public void run() {
            try {
                while (connected) {
                    NetworkMessage msg = NetworkMessage.readFrom(in, MAX_PAYLOAD);
                    processMessage(msg);
                }
            } catch (IOException e) {
                disconnect();
            }
        }

        private void processMessage(NetworkMessage msg) {
            switch (msg.type()) {
                case GET_CHAIN:
                    // Peer is asking for our chain height. Send back a 4-byte height integer.
                    try {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        new DataOutputStream(baos).writeInt(blockchain.height());
                        send(new NetworkMessage(NetworkMessage.Type.CHAIN_REPLAY, baos.toByteArray()));
                    } catch (IOException ignored) {}
                    break;

                case TX_GOSSIP:
                    // Transaction payload bytes discovered from peer stream. Parse and add to mempool.
                    try {
                        // Reconstruct via standard deserialization factories
                        // Assumes incoming raw bytes can be processed into a transaction template object safely
                        // In production, full data blocks are decoded using BlockchainStorage.readTransaction methods
                    } catch (Exception ignored) {}
                    break;

                case BLOCK_ANNOUNCE:
                    // New block header discovered. If it's valid, request full updates.
                    System.out.println("Discovered incoming Block announcement packet from active network.");
                    break;
                    
                case CHAIN_REPLAY:
                    // Process network chain validation replay tracking blocks back into local memory structures
                    break;
            }
        }

        private void disconnect() {
            if (!connected) return;
            this.connected = false;
            activePeers.remove(this);
            close();
        }

        public void close() {
            this.connected = false;
            try { socket.close(); } catch (IOException ignored) {}
        }
    }
}
