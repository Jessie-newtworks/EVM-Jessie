package org.evmtracker.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.MouseAdapter;

/**
 * A see-through cover laid over a window (as its glass pane) while a file opens or saves in the background:
 * it shows what is happening with a moving progress bar and swallows clicks and keys, so nothing is edited
 * half way through, while the window itself still repaints and can be moved.
 */
public class BusyCover extends JComponent {
    private final JLabel label = new JLabel();
    private final JProgressBar bar = new JProgressBar();
    private final Timer delay;

    public BusyCover() {
        setLayout(new GridBagLayout());
        setOpaque(false);
        JPanel box = new JPanel(new BorderLayout(0, 8));
        box.setBackground(Color.WHITE);
        box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(190, 198, 210)),
                BorderFactory.createEmptyBorder(14, 22, 14, 22)));
        label.setFont(label.getFont().deriveFont(Font.BOLD, label.getFont().getSize2D() + 1f));
        bar.setIndeterminate(true);
        box.add(label, BorderLayout.NORTH);
        box.add(bar, BorderLayout.CENTER);
        add(box);
        MouseAdapter eat = new MouseAdapter() { };
        addMouseListener(eat);
        addMouseMotionListener(eat);
        addMouseWheelListener(eat);
        addKeyListener(new KeyAdapter() { });
        setFocusTraversalKeysEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        // Quick jobs finish before the cover shows, so it does not flash; the input is blocked from the start.
        delay = new Timer(250, e -> { if (isVisible()) { box.setVisible(true); repaint(); } });
        delay.setRepeats(false);
        box.setVisible(false);
    }

    public boolean isBusy() { return isVisible(); }

    public void start(String message) {
        label.setText(message);
        getComponent(0).setVisible(false);
        setVisible(true);
        requestFocusInWindow();
        delay.restart();
    }

    public void stop() {
        delay.stop();
        setVisible(false);
    }

    @Override protected void paintComponent(Graphics g) {
        if (!getComponent(0).isVisible()) return;
        g.setColor(new Color(255, 255, 255, 140));
        g.fillRect(0, 0, getWidth(), getHeight());
    }
}
