package org.evmtracker.ui;

import org.evmtracker.io.TemplateReader;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Developer aid: renders every tab of a project to PNG files (run under Xvfb). */
public class Screenshots {
    public static void main(String[] a) throws Exception {
        final File f = new File(a[0]);
        final File out = new File(a[1]);
        out.mkdirs();
        SwingUtilities.invokeAndWait(() -> {
            try {
                ProjectContext ctx = new ProjectContext(f, TemplateReader.read(f));
                ProjectPanel pp = new ProjectPanel(ctx);
                JFrame fr = new JFrame();
                fr.getContentPane().add(pp);
                fr.setSize(Integer.getInteger("w", 1500), Integer.getInteger("h", 950));
                fr.setVisible(true);
                JTabbedPane tabs = (JTabbedPane) pp.getComponent(0);
                for (int i = 0; i < tabs.getTabCount(); i++) {
                    tabs.setSelectedIndex(i);
                    fr.validate();
                    BufferedImage img = new BufferedImage(fr.getWidth(), fr.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = img.createGraphics();
                    fr.getContentPane().paint(g);
                    g.dispose();
                    ImageIO.write(img, "png", new File(out, i + "_" + tabs.getTitleAt(i) + ".png"));
                }
                fr.dispose();
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        System.exit(0);
    }
}
