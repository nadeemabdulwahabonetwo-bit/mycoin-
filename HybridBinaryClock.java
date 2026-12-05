package com.mycompany.mavenproject5;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * A sleek Hybrid Digital & Binary (BCD + Pure Binary) Clock in Java Swing.
 */
public class HybridBinaryClock extends JFrame {

    enum DisplayMode {
        HYBRID_BCD("Mode: Hybrid (BCD + Digital)"),
        HYBRID_PURE("Mode: Hybrid (Pure Binary + Digital)"),
        BCD_ONLY("Mode: BCD Binary Only"),
        PURE_ONLY("Mode: Pure Binary Only");

        final String label;
        DisplayMode(String label) { this.label = label; }
    }

    private boolean use24Hour = true;
    private DisplayMode mode = DisplayMode.HYBRID_BCD;

    private final ClockPanel clockPanel;
    private final JButton modeBtn;
    private final JButton formatBtn;

    public HybridBinaryClock() {
        super("Hybrid Digital & Binary Clock");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(760, 520);
        setMinimumSize(new Dimension(620, 440));
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(10, 14, 24));
        setLayout(new BorderLayout());

        // Top Control Bar
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 12));
        topBar.setOpaque(false);

        modeBtn = createButton(mode.label);
        formatBtn = createButton("24H Format");

        modeBtn.addActionListener(e -> {
            DisplayMode[] all = DisplayMode.values();
            mode = all[(mode.ordinal() + 1) % all.length];
            modeBtn.setText(mode.label);
            clockPanel.repaint();
        });

        formatBtn.addActionListener(e -> {
            use24Hour = !use24Hour;
            formatBtn.setText(use24Hour ? "24H Format" : "12H Format");
            clockPanel.repaint();
        });

        topBar.add(modeBtn);
        topBar.add(formatBtn);
        add(topBar, BorderLayout.NORTH);

        // Main Clock Canvas
        clockPanel = new ClockPanel();
        add(clockPanel, BorderLayout.CENTER);

        // Refresh 10 times per second for crisp second transitions
        new Timer(100, e -> clockPanel.repaint()).start();
    }

    private JButton createButton(String text) {
        JButton btn = new JButton(text);
        btn.setFocusPainted(false);
        btn.setForeground(new Color(240, 244, 252));
        btn.setBackground(new Color(22, 30, 48));
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(56, 72, 108), 1, true),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)
        ));
        return btn;
    }

    private final class ClockPanel extends JPanel {

        ClockPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            double cx = w / 2.0;
            double cy = h / 2.0;

            LocalDateTime now = LocalDateTime.now();
            int rawHour = now.getHour();
            int hour = use24Hour ? rawHour : (rawHour % 12 == 0 ? 12 : rawHour % 12);
            int minute = now.getMinute();
            int second = now.getSecond();

            boolean showDigital = (mode == DisplayMode.HYBRID_BCD || mode == DisplayMode.HYBRID_PURE);
            boolean usePureBinary = (mode == DisplayMode.HYBRID_PURE || mode == DisplayMode.PURE_ONLY);

            // Card Container
            int cardW = 540;
            int cardH = showDigital ? 340 : 230;
            int cardX = (int) (cx - cardW / 2.0);
            int cardY = (int) (cy - cardH / 2.0) - 10;

            g2.setColor(new Color(17, 23, 38));
            g2.fillRoundRect(cardX, cardY, cardW, cardH, 24, 24);
            g2.setColor(new Color(45, 58, 88));
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(cardX, cardY, cardW, cardH, 24, 24);

            double currentY = cardY + 34;

            // 1. Draw Binary LED Matrix
            if (usePureBinary) {
                drawPureBinary(g2, cx, currentY, hour, minute, second);
                currentY += 155;
            } else {
                drawBcdMatrix(g2, cx, currentY, hour, minute, second);
                currentY += 165;
            }

            // 2. Draw Digital Readout (if Hybrid mode is active)
            if (showDigital) {
                g2.setColor(new Color(255, 255, 255, 20));
                g2.drawLine(cardX + 40, (int) currentY - 8, cardX + cardW - 40, (int) currentY - 8);

                String timeStr = use24Hour
                        ? String.format("%02d:%02d:%02d", hour, minute, second)
                        : String.format("%d:%02d:%02d %s", hour, minute, second, rawHour >= 12 ? "PM" : "AM");

                g2.setFont(new Font("Monospaced", Font.BOLD, 52));
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(new Color(248, 250, 252));
                g2.drawString(timeStr, (int) (cx - fm.stringWidth(timeStr) / 2.0), (int) currentY + 46);
                currentY += 72;
            }

            // 3. Draw Date Footer
            String dateStr = now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")).toUpperCase();
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            FontMetrics fmDate = g2.getFontMetrics();
            g2.setColor(new Color(148, 163, 184));
            g2.drawString(dateStr, (int) (cx - fmDate.stringWidth(dateStr) / 2.0), (int) currentY + 12);

            g2.dispose();
        }

        /**
         * Draws a 6-column Binary-Coded Decimal (BCD) clock:
         * [H10 H1] : [M10 M1] : [S10 S1]
         */
        private void drawBcdMatrix(Graphics2D g2, double cx, double topY, int hour, int min, int sec) {
            int[] digits = {
                    hour / 10, hour % 10,
                    min / 10,  min % 10,
                    sec / 10,  sec % 10
            };
            int[] maxRows = {2, 4, 3, 4, 3, 4};
            String[] colHeaders = {"H", "H", "M", "M", "S", "S"};
            boolean[] isTens = {true, false, true, false, true, false};

            int cellSize = 26;
            int gapX = 12;
            int gapY = 8;
            int groupGap = 24;

            double totalW = 6 * cellSize + 3 * gapX + 2 * groupGap;
            double startX = cx - totalW / 2.0;

            Color goldOn = new Color(245, 158, 11);   // Tens columns
            Color cyanOn = new Color(56, 189, 248);   // Ones columns
            Color offFill = new Color(28, 37, 58);
            Color offStroke = new Color(52, 66, 98);

            // Bit weight guide (8, 4, 2, 1)
            g2.setFont(new Font("Monospaced", Font.BOLD, 11));
            g2.setColor(new Color(130, 145, 175));
            for (int bit = 0; bit < 4; bit++) {
                double by = topY + (3 - bit) * (cellSize + gapY);
                g2.drawString(String.valueOf(1 << bit), (float) (startX - 22), (float) (by + 18));
            }

            double curX = startX;
            for (int col = 0; col < 6; col++) {
                int val = digits[col];
                int rows = maxRows[col];
                Color activeColor = isTens[col] ? goldOn : cyanOn;

                for (int bit = 0; bit < rows; bit++) {
                    boolean isOn = ((val >> bit) & 1) == 1;
                    double bx = curX;
                    double by = topY + (3 - bit) * (cellSize + gapY);

                    if (isOn) {
                        // LED Glow
                        g2.setColor(new Color(activeColor.getRed(), activeColor.getGreen(), activeColor.getBlue(), 65));
                        g2.fill(new RoundRectangle2D.Double(bx - 4, by - 4, cellSize + 8, cellSize + 8, 10, 10));
                        g2.setColor(activeColor);
                    } else {
                        g2.setColor(offFill);
                    }
                    g2.fill(new RoundRectangle2D.Double(bx, by, cellSize, cellSize, 7, 7));

                    g2.setColor(isOn ? Color.WHITE : offStroke);
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(new RoundRectangle2D.Double(bx, by, cellSize, cellSize, 7, 7));
                }

                // Column label (H, M, S)
                g2.setFont(new Font("Monospaced", Font.BOLD, 11));
                g2.setColor(new Color(148, 163, 184));
                g2.drawString(colHeaders[col], (float) (curX + 9), (float) (topY + 4 * (cellSize + gapY) + 12));

                // Separator dots between Hours, Minutes, and Seconds
                if (col == 1 || col == 3) {
                    double sepX = curX + cellSize + groupGap / 2.0 - 2.5;
                    g2.setColor(new Color(148, 163, 184, 140));
                    g2.fill(new Ellipse2D.Double(sepX, topY + 1.5 * (cellSize + gapY), 5, 5));
                    g2.fill(new Ellipse2D.Double(sepX, topY + 2.5 * (cellSize + gapY), 5, 5));
                    curX += cellSize + groupGap;
                } else {
                    curX += cellSize + gapX;
                }
            }
        }

        /**
         * Draws a 3-row Pure Binary clock (32, 16, 8, 4, 2, 1):
         * Row 1: Hours (0-23)
         * Row 2: Minutes (0-59)
         * Row 3: Seconds (0-59)
         */
        private void drawPureBinary(Graphics2D g2, double cx, double topY, int hour, int min, int sec) {
