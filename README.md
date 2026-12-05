# 🪙 MyCoin Core (`MYCOIN-CORE-J27-V1`)

A custom, zero-dependency Layer-1 Proof-of-Work cryptocurrency blockchain ecosystem, peer-to-peer (P2P) network, and **Hybrid Digital & Binary Clock** suite written natively in modern Java (Java 17–27).

Unlike simplified blockchain tutorials that only chain in-memory objects, **MyCoin** implements full cryptographic ownership, an atomic UTXO state machine, a thread-safe transaction mempool, crash-safe binary file persistence, TCP socket gossiping, a West Yorkshire 6-city combinatorics Proof-of-Work mining puzzle, and interactive binary/digital visualization GUIs.

---

## ✨ Key Architectural Features

* **Zero External Dependencies:** Built 100% using the Java Standard Library (`java.security`, `java.nio`, `java.net`, `java.net.http`, `javax.swing`).
* **Elliptic Curve Cryptography (`Wallet.java`):** Generates `secp256r1` keypairs, signs transaction inputs using `SHA256withECDSA`, and derives `M`-prefixed Base64URL network addresses bound directly to public keys.
* **6-City Combinatorics Mining Puzzle (`CityUtils.java` & `MiningEngine.java`):** Beyond standard leading-zero hash targets, the first 6 bytes of every candidate block hash dictate distances across 6 West Yorkshire towns and cities (*Bradford, Mirfield, Leeds, Dewsbury, Huddersfield, Shipley*). Nodes compute combinations (\(\binom{n}{r}\)) dynamically—if any value is non-positive or the collective sum is odd, the block is rejected.
* **Atomic UTXO State Engine (`UTXOSet.java`):** Enforces two-stage block validation. Standard transactions are verified and fee-aggregated first, followed by strict validation of the single coinbase reward cap.
* **Thread-Safe Mempool (`Mempool.java`):** Stages unconfirmed transactions, prevents in-flight double-spends, verifies signatures, and prioritizes transactions by fee bounty for miners.
* **Little-Endian Binary Serialization (`Block.java` & `Transaction.java`):** Eliminates string-encoding malleability using fixed-width, 96-byte binary block headers and canonical transaction byte streams.
* **Self-Verifying Disk Persistence (`BlockchainStorage.java` & `WalletStorage.java`):** Flushes ledger data atomically using temporary file swaps (`ATOMIC_MOVE`). On startup, the node replays every block from genesis through consensus rules to rebuild the UTXO set without blindly trusting disk state.
* **P2P Socket Networking (`P2PNode.java` & `NetworkMessage.java`):** Multi-threaded TCP `ServerSocket` listeners and outbound gossip routers using a custom 4-byte command-prefixed binary protocol (`TX_GP`, `BL_AN`, `GT_CH`, `CH_RP`).
* **Binary × Digital Crypto Zeta Clock (`CryptoZetaClock.java`):** A 60 FPS Java Swing dashboard combining:
  * **4-Mode Binary & Digital Clock Hub:** Cycles between **Dual (BCD + Digital)**, **BCD Binary Only**, **Pure Binary + Digital**, and **Digital Only**.
  * **Euler-Accelerated Critical-Line Spiral \(\zeta(\frac{1}{2} + it)\):** Uses 36-term binomial Euler acceleration weights to trace \(\zeta(\frac{1}{2} + it)\) starting at the first non-trivial zero (t ≈ 14.1347), plotting live crypto nodes along the curve and firing origin (0 + 0i) shockwaves.
  * **Live Magnitude Waveform HUD:** Displays a real-time \(\lvert\zeta(\frac{1}{2} + it)\rvert\) oscilloscope wave and `ZEROS HIT` counter.
  * **Live MyCoin (`MYC`) Node Integration:** Tracks wallet balance, mempool transaction count, live block height (`[Blk #N]`), CoinGecko market feeds (GBP/USD), Zeta zero price-crossing alerts, full-screen Kiosk Mode, and one-click background block mining.
* **Standalone Hybrid Digital & Binary Clock (`HybridBinaryClock.java`):** A lightweight, standalone Java Swing desktop clock featuring glowing LED matrices with bit-weight guides (`8-4-2-1` for 6-column BCD and `32-16-8-4-2-1` for 3-row Pure Binary), 12H/24H toggles, and four display modes.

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
| **`CryptoZetaClock.java`** | Binary × Digital Riemann Zeta \(\zeta(\frac{1}{2} + it)\) clock, live crypto ticker, magnitude wave HUD, and MYC mining console. |
| **`HybridBinaryClock.java`** | Standalone Hybrid Digital & Binary (BCD / Pure Binary) desktop clock utility. |
| **`Playground.java`** | Sandboxed, single-node dry-run test harness (in-memory only). |
| **`Main.java`** | Full multi-node P2P network simulation (boots Node 1 on `:9999` and Node 2 on `:8888`) + launches the `CryptoZetaClock` GUI. |

---

## 🚀 Getting Started (Apache NetBeans / Maven)

### Prerequisites
* **Java Development Kit (JDK):** Java 17 or higher (Tested on JDK 27).
* **IDE:** Apache NetBeans 25+ (or any Maven-compatible IDE).

### Running the Project
1. Clone or download this repository into your NetBeans Projects directory.
2. Open the project in **Apache NetBeans** and select **Clean and Build**.
3. **To run the standalone consensus test:** Right-click `Playground.java` and select **Run File**.
4. **To run the standalone Hybrid Digital & Binary Clock:** Right-click `HybridBinaryClock.java` and select **Run File**.
5. **To run the dual-node P2P network & Binary CryptoZetaClock GUI:** Right-click `Main.java` (or run the main project) to:
   * Spin up Node 1 (`127.0.0.1:9999`) and Node 2 (`127.0.0.1:8888`).
   * Mine the Genesis block and gossip a signed transaction over TCP sockets.
   * Launch the **Binary × Digital Crypto Zeta Clock** window connected to Node 1's live wallet, mempool, and blockchain.

### Clock & Dashboard Controls
* **`⛏️ Mine MYC`:** Solves the 6-city combinatorics & SHA-256 Proof-of-Work puzzle on a background thread, appends the block to Node 1, and updates your `MYC` balance live.
* **`Mode` Toggle:** Cycles between BCD Binary, Pure Binary, Hybrid (Binary + Digital), and Digital Only views.
* **`24H / 12H`:** Toggles 24-hour and 12-hour AM/PM time formatting across both binary and digital displays.
* **`GBP (£) / USD ($)`:** Switches live pricing across `MYC`, `BTC`, `ETH`, `SOL`, `XRP`, and altcoins.
* **`+ Altcoin`:** Dynamically loads `LINK`, `AVAX`, `DOT`, and `SUI` into the bottom ticker dock and plots them onto the Zeta spiral.
* **`Zero Alerts`:** Arms a (0 + 0i) Zeta zero-crossing price alert with audio chime and banner notification.
* **`Kiosk Mode` (`F11` / `Esc`):** Enters borderless full-screen display mode with auto-hiding controls.

---

## 🔄 System & UI Architecture

```text
[Wallet] ──(Signs Input)──► [Mempool] ──(Fee Priority)──► [Block Template]
                                                                 │
[Blockchain] ◄──(UTXO Replay)── [Block] ◄──(6-City Puzzle)── [MiningEngine]
     │  ▲
     │  └──(Interactive Mine / Telemetry)──► [CryptoZetaClock (BCD + Zeta GUI)]
     │
     ├──(TCP Gossip)────► [P2PNode (:9999 ↔ :8888)]
     └──(ATOMIC_MOVE)───► [chain.bin]

[HybridBinaryClock] ───► Standalone BCD & Pure Binary Desktop Timepiece
```

---

## ⚠️ Disclaimer
This project was built for educational, mathematical, and cryptographic experimentation purposes. `WalletStorage` writes private keys to disk unencrypted—do not use these keys or network configurations to secure real-world financial assets.
