package org.evmtracker.ui;

import java.awt.*;

/** Sizes windows to fit the screen they open on, whatever its size and display scaling. */
public final class Screens {
    private Screens() {}

    /** The usable area (without the taskbar) of the screen holding most of {@code near}, or of the main screen. */
    public static Rectangle usable(Component near) {
        GraphicsConfiguration gc = near != null ? near.getGraphicsConfiguration() : null;
        if (gc == null) gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(b.x + in.left, b.y + in.top, b.width - in.left - in.right, b.height - in.top - in.bottom);
    }

    /**
     * Sizes {@code w} to the preferred size, shrunk to at most {@code fraction} of the usable screen, and centers it on
     * {@code owner} (or the screen).
     */
    public static void fit(Window w, int prefWidth, int prefHeight, double fraction, Component owner) {
        Rectangle s = usable(owner != null ? owner : w);
        w.setSize(Math.min(prefWidth, (int) (s.width * fraction)), Math.min(prefHeight, (int) (s.height * fraction)));
        w.setLocationRelativeTo(owner);
        if (owner == null) w.setLocation(s.x + (s.width - w.getWidth()) / 2, s.y + (s.height - w.getHeight()) / 2);
    }

    /** True when enough of {@code r} lies on some screen to grab the title bar (screens change between sessions). */
    public static boolean onSomeScreen(Rectangle r) {
        for (GraphicsDevice d : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            Rectangle i = d.getDefaultConfiguration().getBounds().intersection(new Rectangle(r.x, r.y, r.width, 40));
            if (i.width >= 120 && i.height >= 20) return true;
        }
        return false;
    }
}
