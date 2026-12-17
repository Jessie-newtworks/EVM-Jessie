package org.evmtracker.present;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.util.List;

/**
 * Full-screen slide show on the screen the app is on. Right, Space, Page Down or a click go forward;
 * Left, Page Up or a right-click go back; Home and End jump; Esc closes.
 */
public class PresentWindow extends JFrame {
    private final List<Deck.Slide> slides;
    private int at;
    private final JComponent view = new JComponent() {
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, getWidth(), getHeight());
            double sc = Math.min(getWidth() / (double) Canvas.W, getHeight() / (double) Canvas.H);
            double ox = (getWidth() - Canvas.W * sc) / 2, oy = (getHeight() - Canvas.H * sc) / 2;
            AffineTransform t = g.getTransform();
            g.translate(ox, oy);
            g.scale(sc, sc);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, Canvas.W, Canvas.H);
            if (!slides.isEmpty()) slides.get(at).draw(new G2Canvas(g), at + 1, slides.size());
            g.setTransform(t);
            g.dispose();
        }
    };

    public PresentWindow(Component owner, List<Deck.Slide> slides) {
        super("Present");
        this.slides = slides;
        setUndecorated(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        GraphicsConfiguration gc = owner != null && owner.getGraphicsConfiguration() != null ? owner.getGraphicsConfiguration()
                : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        setBounds(gc.getBounds());
        getContentPane().add(view);
        view.setFocusable(true);
        view.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_RIGHT: case KeyEvent.VK_DOWN: case KeyEvent.VK_SPACE: case KeyEvent.VK_PAGE_DOWN: case KeyEvent.VK_ENTER: go(at + 1); break;
                    case KeyEvent.VK_LEFT: case KeyEvent.VK_UP: case KeyEvent.VK_PAGE_UP: case KeyEvent.VK_BACK_SPACE: go(at - 1); break;
                    case KeyEvent.VK_HOME: go(0); break;
                    case KeyEvent.VK_END: go(slides.size() - 1); break;
                    case KeyEvent.VK_ESCAPE: dispose(); break;
                    default:
                }
            }
        });
        view.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { go(SwingUtilities.isRightMouseButton(e) ? at - 1 : at + 1); }
        });
        view.setToolTipText(null);
    }

    private void go(int i) {
        if (i < 0 || i >= slides.size()) return;
        at = i;
        view.repaint();
    }

    public static void show(Component owner, List<Deck.Slide> slides) {
        if (slides.isEmpty()) { JOptionPane.showMessageDialog(owner, "There is nothing to present."); return; }
        PresentWindow w = new PresentWindow(owner, slides);
        w.setVisible(true);
        w.view.requestFocusInWindow();
    }
}
