package org.evmtracker.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Developer aid: opens the portfolio window on a folder and saves a picture of it. */
public class PortfolioShot {
    public static void main(String[] a) throws Exception {
        final PortfolioWindow[] w = new PortfolioWindow[1];
        SwingUtilities.invokeAndWait(() -> { w[0] = new PortfolioWindow(null, new File(a[0]), f -> {}); w[0].setVisible(true); });
        Thread.sleep(Integer.parseInt(a.length > 2 ? a[2] : "20000"));
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage img = new BufferedImage(w[0].getWidth(), w[0].getHeight(), BufferedImage.TYPE_INT_RGB);
            w[0].getContentPane().paint(img.getGraphics());
            try { ImageIO.write(img, "png", new File(a[1])); } catch (Exception e) { throw new RuntimeException(e); }
        });
        System.exit(0);
    }
}
