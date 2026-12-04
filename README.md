# 🪙 MyCoin Core (`MYCOIN-CORE-J27-V1`)

A custom, zero-dependency Layer-1 Proof-of-Work cryptocurrency blockchain ecosystem and peer-to-peer (P2P) network written natively in modern Java (Java 17–27).

Unlike simplified blockchain tutorials that only chain in-memory objects, **MyCoin** implements full cryptographic ownership, an atomic UTXO state machine, a thread-safe transaction mempool, binary file persistence, TCP socket gossiping, and a custom topological Proof-of-Work mining puzzle.

---

## ✨ Key Architectural Features

* **Zero External Dependencies:** Built 100% using the Java Standard Library (`java.security`, `java.nio`, `java.net`).
* **Elliptic Curve Cryptography (`Wallet.java`):** Generates `secp256r1` keypairs, signs transaction inputs using `SHA256withECDSA`, and derives `M`-prefixed Base64URL network addresses bound directly to public keys.
* **6-City Combinatorics Mining Puzzle (`CityUtils.java` & `MiningEngine.java`):** Beyond standard leading-zero hash targets, the first 6 bytes of every candidate block hash dictate distances across 6 West Yorkshire towns/cities (*Bradford, Mirfield, Leeds, Dewsbury, Huddersfield, Shipley*). Nodes compute combinations dynamically—if any value is non-positive or the collective sum is odd, the block is rejected.
* **Atomic UTXO State Engine (`UTXOSet.java`):** Enforces two-stage block validation. Standard transactions are verified and fee-aggregated first, followed by strict validation of the single coinbase reward cap.
* **Thread-Safe Mempool (`Mempool.java`):** Stages unconfirmed transactions, prevents in-flight double-spends, verifies signatures, and prioritizes transactions by fee bounty for miners.
* **Little-Endian Binary Serialization (`Block.java` & `Transaction.java`):** Eliminates string-encoding malleability using fixed-width, 96-byte binary block headers and canonical transaction byte streams.
* **Self-Verifying Disk Persistence (`BlockchainStorage.java` & `WalletStorage.java`):** Flushes ledger data atomically using temporary file swaps (`ATOMIC_MOVE`). On startup, the node replays every block from genesis through consensus rules to rebuild the UTXO set without blindly trusting disk state.
* **P2P Socket Networking (`P2PNode.java` & `NetworkMessage.java`):** Multi-threaded TCP `ServerSocket` listeners and outbound gossip routers using a custom 4-byte command-prefixed binary protocol (`TX_GP`, `BL_AN`, `GT_CH`, `CH_RP`).

---

## 📂 Project Structure (`com.mycompany.mavenproject5`)

| File | Responsibility |
| :--- | :--- |
| **`CryptoUtils.java`** | Single & Double SHA-256 hashing and lowercase `HexFormat` conversions. |
| **`CityUtils.java`** | Combinatorial math engine (\(\binom{n}{r}\)) powering the 6-city consensus constraint. |
| **`Wallet.java`** | EC keypair management, signing, signature verification, and `'M'` address derivation. |
| **`WalletStorage.java`** | Atomic binary persistence for PKCS#8 private keys and SPKI public keys. |
| **`Transaction.java`** | Immutable transaction records (`Input`, `Output`), coinbase factories, and `sighash` builders. |
| **`Mempool.java`** | Concurrent staging buffer, double-spend shield, and fee-based mining template sorter. |
| **`Block.java`** | Immutable block container, Merkle root calculator, and 96-byte Little-Endian header serializer. |
| **`MiningEngine.java`** | Deterministic and randomized nonce/seed search loops enforcing difficulty & city math. |
| **`UTXOSet.java`** | Unspent Transaction Output ledger tracking balances and atomic block state transitions. |
| **`Blockchain.java`** | Chain tip manager, consensus rule enforcer, and full-history replay validator. |
| **`BlockchainStorage.java`** | Crash-safe binary ledger writer and self-verifying disk loader. |
| **`NetworkMessage.java`** | Length-prefixed binary packet framing for P2P node communication. |
| **`P2PNode.java`** | Background TCP socket server and multi-threaded peer gossip router. |
| **`Playground.java`** | Sandboxed, single-node dry-run test harness (in-memory only). |
| **`Main.java`** | Full multi-node P2P network simulation (boots Node 1 on `:9999` and Node 2 on `:8888`). |

---

## 🚀 Getting Started (Apache NetBeans / Maven)

### Prerequisites
* **Java Development Kit (JDK):** Java 17 or higher (Tested on JDK 27).
* **IDE:** Apache NetBeans 25+ (or any Maven-compatible IDE).

### Running the Project
1. Clone or download this repository into your NetBeans Projects directory.
2. Open the project in **Apache NetBeans** and select **Clean and Build**.
3. **To run the standalone consensus test:** Right-click `Playground.java` and select **Run File**.
4. **To run the dual-node P2P network simulation:** Right-click `Main.java` (or run the main project) to spin up two local nodes, mine the genesis block, gossip a signed transaction over TCP sockets, mine Block 1, and verify disk persistence.

---

## 🔄 Transaction & Consensus Lifecycle

```text
[Wallet] ──(Signs Input)──► [Mempool] ──(Fee Priority)──► [Block Template]
                                                                 │
[Blockchain] ◄──(UTXO Replay)── [Block] ◄──(6-City Puzzle)── [MiningEngine]
     │
     └──(ATOMIC_MOVE)──► [chain.bin]
```

---

## ⚠️ Disclaimer
This project was built for educational, architectural, and cryptographic experimentation purposes. `WalletStorage` writes private keys to disk unencrypted—do not use these keys or network configurations to secure real-world financial assets.
