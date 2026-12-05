package com.mycompany.mavenproject5;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Integrated Riemann Zeta ζ(1/2 + it) Digital Clock & Live MyCoin Node Dashboard.
 */
public class CryptoZetaClock extends JFrame {

    // --- Coin Data Model ---
    static class Coin {
        final String id;
        final String symbol;
        final Color color;
        volatile double priceGbp;
        volatile double priceUsd;
        volatile double change24h;
        volatile Double alertTarget = null;
        volatile boolean alertTriggered = false;

        Coin(String id, String symbol, Color color, double priceGbp, double priceUsd, double change24h) {
            this.id = id;
            this.symbol = symbol;
            this.color = color;
            this.priceGbp = priceGbp;
            this.priceUsd = priceUsd;
            this.change24h = change24h;
        }
    }

    // --- MyCoin Node Integration State ---
    private final Blockchain blockchain;
    private final Mempool mempool;
    private final Wallet nodeWallet;
    private final Coin myCoinTicker;

    // --- Application State ---
    private final List<Coin> coins = new CopyOnWriteArrayList<>();
    private final Queue<Coin> altcoinPool = new ConcurrentLinkedQueue<>();
    private volatile String focusedCoinId = "mycoin";
    private volatile boolean use24Hour = true;
    private volatile boolean useGbp = true;
    private volatile String feedStatus = "Live Node & Market Feed";
    private volatile Color feedColor = new Color(52, 211, 153);

    // Kiosk & Alert UI State
    private boolean isKioskMode = false;
    private long lastMouseMoveMs = System.currentTimeMillis();
    private volatile String activeAlertBanner = "";
    private volatile long alertBannerExpiryMs = 0;

    // UI Components
    private final SpiralCanvas canvas;
    private final JPanel topBar;
    private final JPanel bottomDock;
    private final JButton formatBtn;
    private final JButton currencyBtn;
    private final JButton addCoinBtn;
    private final JButton mineMyCoinBtn;
    private final JButton alertBtn;
    private final JButton kioskBtn;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    public CryptoZetaClock(Blockchain blockchain, Mempool mempool, Wallet nodeWallet) {
        super("Riemann Zeta ζ(1/2 + it) — MyCoin & Crypto Digital Clock");
        this.blockchain = Objects.requireNonNull(blockchain, "blockchain");
        this.mempool = Objects.requireNonNull(mempool, "mempool");
        this.nodeWallet = Objects.requireNonNull(nodeWallet, "nodeWallet");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1140, 740);
        setMinimumSize(new Dimension(840, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(7, 9, 15));
        setLayout(new BorderLayout());

        // 1. Register Native MyCoin (MYC) Ticker first
        this.myCoinTicker = new Coin("mycoin", "MYC", new Color(168, 85, 247), 12.50, 15.80, 14.20);
        coins.add(myCoinTicker);

        // 2. Initialize External Market Coins (BTC, ETH, SOL, XRP)
        Coin btc = new Coin("bitcoin", "BTC", new Color(245, 158, 11), 74200.0, 94800.0, 2.45);
        btc.alertTarget = 74250.0;
        coins.add(btc);
        coins.add(new Coin("ethereum", "ETH", new Color(129, 140, 248), 2680.0, 3420.0, 1.82));
        coins.add(new Coin("solana", "SOL", new Color(45, 212, 191), 178.0, 227.0, -1.15));
        coins.add(new Coin("ripple", "XRP", new Color(56, 189, 248), 1.85, 2.36, 5.12));

        // Additional Altcoins
        altcoinPool.add(new Coin("chainlink", "LINK", new Color(59, 130, 246), 14.80, 18.90, 4.10));
        altcoinPool.add(new Coin("avalanche-2", "AVAX", new Color(239, 68, 68), 31.20, 39.80, -1.80));
        altcoinPool.add(new Coin("polkadot", "DOT", new Color(236, 72, 153), 6.40, 8.15, 2.30));
        altcoinPool.add(new Coin("sui", "SUI", new Color(6, 182, 212), 2.85, 3.62, 6.70));

        // Top Bar Controls
        topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 14));
        topBar.setOpaque(false);

        mineMyCoinBtn = createStyledButton("⛏️ Mine MYC Block");
        mineMyCoinBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(168, 85, 247), 1, true),
                BorderFactory.createEmptyBorder(6, 13, 6, 13)
        ));

        formatBtn = createStyledButton("24H");
        currencyBtn = createStyledButton("GBP (£)");
        addCoinBtn = createStyledButton("+ Altcoin");
        alertBtn = createStyledButton("Zero Alerts");
        kioskBtn = createStyledButton("Kiosk Mode");

        mineMyCoinBtn.addActionListener(e -> triggerBackgroundMine());

        formatBtn.addActionListener(e -> {
            use24Hour = !use24Hour;
            formatBtn.setText(use24Hour ? "24H" : "12H");
        });

        currencyBtn.addActionListener(e -> {
            useGbp = !useGbp;
            currencyBtn.setText(useGbp ? "GBP (£)" : "USD ($)");
            rebuildTickerDock();
        });

        addCoinBtn.addActionListener(e -> {
            Coin next = altcoinPool.poll();
            if (next != null) {
                coins.add(next);
                focusedCoinId = next.id;
                rebuildTickerDock();
                fetchLivePrices();
                if (altcoinPool.isEmpty()) {
                    addCoinBtn.setEnabled(false);
                    addCoinBtn.setText("Max Coins");
                }
            }
        });

        alertBtn.addActionListener(e -> openAlertDialog());
        kioskBtn.addActionListener(e -> toggleKioskMode());

        topBar.add(mineMyCoinBtn);
        topBar.add(formatBtn);
        topBar.add(currencyBtn);
        topBar.add(addCoinBtn);
        topBar.add(alertBtn);
        topBar.add(kioskBtn);

        // Bottom Ticker Dock
        bottomDock = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 14));
        bottomDock.setOpaque(false);
        rebuildTickerDock();

        // Main Spiral & Digital Clock Canvas
        canvas = new SpiralCanvas();
        canvas.setLayout(new BorderLayout());
        canvas.add(topBar, BorderLayout.NORTH);
        canvas.add(bottomDock, BorderLayout.SOUTH);
        add(canvas, BorderLayout.CENTER);

        // Track Mouse & Keyboard for Kiosk Mode
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (event instanceof MouseEvent) {
                lastMouseMoveMs = System.currentTimeMillis();
                if (isKioskMode && !topBar.isVisible()) {
                    topBar.setVisible(true);
                }
            }
        }, AWTEvent.MOUSE_MOTION_EVENT_MASK);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                if (e.getKeyCode() == KeyEvent.VK_F11) {
                    toggleKioskMode();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE && isKioskMode) {
                    toggleKioskMode();
                }
            }
            return false;
        });

        // Start Background Market Fetcher & Micro-Tick Simulator
        scheduler.scheduleAtFixedRate(this::fetchLivePrices, 0, 45, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::simulateMicroTicks, 2, 2, TimeUnit.SECONDS);

        // Start 60 FPS Animation Timer
        new javax.swing.Timer(16, e -> {
            if (isKioskMode && topBar.isVisible() && (System.currentTimeMillis() - lastMouseMoveMs > 3000)) {
                topBar.setVisible(false);
            }
            canvas.stepAnimation();
            canvas.repaint();
        }).start();
    }

    // --- Interactive MyCoin Mining Action ---
    private void triggerBackgroundMine() {
        mineMyCoinBtn.setEnabled(false);
        mineMyCoinBtn.setText("Solving City Puzzle...");
        CompletableFuture.runAsync(() -> {
            try {
                Transaction cb = Transaction.coinbase(nodeWallet.address(), Blockchain.SUBSIDY);
                List<Transaction> txs = new ArrayList<>();
                txs.add(cb);
                txs.addAll(mempool.getMiningTemplate(10, blockchain.utxoSnapshot()));

                String prevHash = blockchain.isEmpty() ? Block.ZERO_HASH : blockchain.latest().hash();
                Block template = Block.seal(prevHash, System.currentTimeMillis(), 1L, 0L, 7, txs);

                MiningEngine.MiningResult res = MiningEngine.mine(template, 5_000_000);
                if (res.success()) {
                    if (blockchain.isEmpty()) {
                        blockchain.addGenesis(res.mined());
                    } else {
                        blockchain.addBlock(res.mined());
                    }
                    mempool.update(res.mined());
                    myCoinTicker.priceGbp += 0.35;
                    myCoinTicker.priceUsd += 0.45;
                    myCoinTicker.change24h += 1.25;
                    triggerAlert("MINED BLOCK #" + blockchain.height() + " (" + res.attempts() + " hashes) | Wallet: " + blockchain.balanceOf(nodeWallet.address()) + " MYC");
                } else {
                    triggerAlert("Mining attempt exhausted without matching 6-City parity.");
                }
            } finally {
                SwingUtilities.invokeLater(() -> {
                    mineMyCoinBtn.setEnabled(true);
