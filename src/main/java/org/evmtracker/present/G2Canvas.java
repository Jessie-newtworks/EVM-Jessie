package org.evmtracker.present;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;

/** Draws a slide with Java 2D, already scaled so that one unit is one slide point. */
public class G2Canvas implements Canvas {
    public static final String FONT = pickFont();
    private final Graphics2D g;

    public G2Canvas(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static String pickFont() {
        String[] names = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String want : new String[]{"Calibri", "Segoe UI", "Carlito", "Liberation Sans", "DejaVu Sans"})
            for (String n : names) if (n.equalsIgnoreCase(want)) return n;
        return Font.SANS_SERIF;
    }

    @Override public void text(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align) {
        draw(x, y, w, h, s, size, bold, color, align, false);
    }
    @Override public void textTop(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align) {
        draw(x, y, w, h, s, size, bold, color, align, true);
    }
    private void draw(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align, boolean top) {
        if (s == null || s.isEmpty()) return;
        Font f = new Font(FONT, bold ? Font.BOLD : Font.PLAIN, 1).deriveFont((float) size);
        FontRenderContext frc = g.getFontRenderContext();
        List<TextLayout> lines = new ArrayList<TextLayout>();
        for (String para : s.split("\n", -1)) {
            if (para.isEmpty()) { lines.add(new TextLayout(" ", f, frc)); continue; }
            AttributedString as = new AttributedString(para);
            as.addAttribute(TextAttribute.FONT, f);
            LineBreakMeasurer m = new LineBreakMeasurer(as.getIterator(), frc);
            while (m.getPosition() < para.length()) lines.add(m.nextLayout((float) Math.max(w, 1)));
        }
        double lh = size * 1.2, total = lines.size() * lh;
        double ty = top ? y : y + Math.max(0, (h - total) / 2);
        Shape oldClip = g.getClip();
        g.clip(new Rectangle2D.Double(x, y, w, h));
        g.setColor(color);
        for (TextLayout tl : lines) {
            double adv = tl.getAdvance();
            double tx = align == Align.LEFT ? x : align == Align.RIGHT ? x + w - adv : x + (w - adv) / 2;
            tl.draw(g, (float) tx, (float) (ty + (lh - size) / 2 + tl.getAscent()));
            ty += lh;
        }
        g.setClip(oldClip);
    }

    @Override public void rect(double x, double y, double w, double h, Color fill, Color line) {
        Rectangle2D r = new Rectangle2D.Double(x, y, w, h);
        if (fill != null) { g.setColor(fill); g.fill(r); }
        if (line != null) { g.setColor(line); g.setStroke(new BasicStroke(0.75f)); g.draw(r); }
    }

    @Override public void ellipse(double x, double y, double w, double h, Color fill) {
        g.setColor(fill);
        g.fill(new Ellipse2D.Double(x, y, w, h));
    }

    @Override public void chart(org.jfree.chart.JFreeChart ch, double x, double y, double w, double h) {
        // straight onto the slide's graphics, so it is as sharp as the text at any screen size
        ch.setBackgroundPaint(Color.WHITE);
        ch.draw(g, new Rectangle2D.Double(x, y, w, h));
    }

    @Override public void image(BufferedImage img, double x, double y, double w, double h) {
        g.drawImage(img, (int) Math.round(x), (int) Math.round(y), (int) Math.round(w), (int) Math.round(h), null);
    }
}
