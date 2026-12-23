package org.evmtracker.ui;

import org.evmtracker.calc.Xl;
import org.evmtracker.present.G2Canvas;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/** A line chart over dates, drawn with Java 2D. Dates are Excel serial days. */
public final class LineChart {
    public static final class Series {
        public final String name; public final Color color; public final boolean dashed;
        public final TreeMap<Double, Double> points = new TreeMap<>();
        Series(String name, Color color, boolean dashed) { this.name = name; this.color = color; this.dashed = dashed; }
        void add(double serial, double v) { if (!Double.isNaN(v) && !Double.isInfinite(v)) points.put(Math.floor(serial), v); }
    }
    /** A horizontal reference line; label may be null. */
    public record Level(double value, String label, Color color) {}
    /** A dashed vertical line, labeled on its left: at the top, or at the bottom so it clears the lines near the end of the work. */
    record DateLine(double serial, String label, Color color, boolean atTop) {}

    public final String title;
    public final List<Series> series = new ArrayList<>();
    public final List<Level> levels = new ArrayList<>();
    final List<DateLine> dateLines = new ArrayList<>();
    public NumberFormat axisFormat, tipFormat;
    public boolean money;
    /** Fixed scale, or null to fit the data. */
    public double[] range;
    String note;
    double shadeBelow = Double.NaN;

    LineChart(String title) { this.title = title; }
    Series series(String name, Color c, boolean dashed) { Series s = new Series(name, c, dashed); series.add(s); return s; }

    private Rectangle2D plot;
    private double x0, x1, y0, y1;
    private double px(double d) { return plot.getX() + (d - x0) / (x1 - x0) * plot.getWidth(); }
    private double py(double v) { return plot.getMaxY() - (v - y0) / (y1 - y0) * plot.getHeight(); }

    /** A round gridline step (1, 2 or 5 times a power of ten), so the short axis labels such as $1.2M stay exact. */
    static double step(double span, double target) {
        double raw = span / Math.max(1, target), mag = Math.pow(10, Math.floor(Math.log10(raw)));
        for (double m : new double[]{1, 2, 5, 10}) if (m * mag >= raw * 0.999) return m * mag;
        return 10 * mag;
    }

    public void draw(Graphics2D g0, double x, double y, double w, double h) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(x, y, w, h));
        Font tf = new Font(G2Canvas.FONT, Font.BOLD, 13), f = new Font(G2Canvas.FONT, Font.PLAIN, 11), sf = new Font(G2Canvas.FONT, Font.PLAIN, 10);
        FontMetrics tm = g.getFontMetrics(tf), m = g.getFontMetrics(f);
        double top = y + 6;
        while (tm.stringWidth(title) > w - 8 && tf.getSize() > 9) { tf = tf.deriveFont(tf.getSize2D() - 1); tm = g.getFontMetrics(tf); }
        text(g, tf, new Color(40, 40, 40), title, x + (w - tm.stringWidth(title)) / 2, top + tm.getAscent());
        top += tm.getHeight() + 4;
        if (note != null) {
            Font nf = sf.deriveFont(Font.ITALIC);
            FontMetrics nm = g.getFontMetrics(nf);
            text(g, nf, new Color(120, 120, 120), note, x + (w - nm.stringWidth(note)) / 2, top + nm.getAscent());
            top += nm.getHeight() + 2;
        }

        // the scales
        x0 = Double.MAX_VALUE; x1 = -Double.MAX_VALUE; double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (Series s : series) for (var p : s.points.entrySet()) {
            x0 = Math.min(x0, p.getKey()); x1 = Math.max(x1, p.getKey());
            lo = Math.min(lo, p.getValue()); hi = Math.max(hi, p.getValue());
        }
        boolean none = x0 > x1;
        if (none) { x0 = 0; x1 = 1; lo = 0; hi = 1; }
        double padX = Math.max(3, (x1 - x0) * 0.04);
        x0 -= padX; x1 += padX;
        if (range != null) { y0 = range[0]; y1 = range[1]; }
        else { y0 = Math.min(0, lo); y1 = hi > y0 ? hi + (hi - y0) * 0.05 : y0 + (money ? 1000 : 1); }

        // the legend, wrapped to the width, at the bottom
        List<List<Series>> rows = new ArrayList<>();
        double used = Double.MAX_VALUE;
        for (Series s : series) {
            double iw = 26 + m.stringWidth(s.name) + 12;
            if (used + iw > w - 10) { rows.add(new ArrayList<>()); used = 0; }
            rows.get(rows.size() - 1).add(s); used += iw;
        }
        double bottom = y + h - 6 - rows.size() * m.getHeight();
        double ly = bottom;
        for (List<Series> row : rows) {
            double rw = 0;
            for (Series s : row) rw += 26 + m.stringWidth(s.name) + 12;
            double lx = x + (w - rw) / 2;
            for (Series s : row) {
                g.setColor(s.color); g.setStroke(stroke(s.dashed));
                double my = ly + m.getHeight() / 2.0;
                g.draw(new Line2D.Double(lx, my, lx + 20, my));
                text(g, f, Color.DARK_GRAY, s.name, lx + 26, ly + m.getAscent());
                lx += 26 + m.stringWidth(s.name) + 12;
            }
            ly += m.getHeight();
        }
        bottom -= m.getHeight() + 10;

        double st = step(y1 - y0, (bottom - top) / 26);
        double axisW = 0;
        for (double v = Math.ceil(y0 / st - 1e-9) * st; v <= y1 + st * 1e-6; v += st) axisW = Math.max(axisW, m.stringWidth(axisFormat.format(v)));
        plot = new Rectangle2D.Double(x + axisW + 14, top + 6, w - axisW - 14 - 12, bottom - top - 6);
        if (!Double.isNaN(shadeBelow) && shadeBelow > y0) {
            g.setColor(new Color(198, 40, 40, 18));
            double sy = py(Math.min(shadeBelow, y1));
            g.fill(new Rectangle2D.Double(plot.getX(), sy, plot.getWidth(), plot.getMaxY() - sy));
        }
        for (double v = Math.ceil(y0 / st - 1e-9) * st; v <= y1 + st * 1e-6; v += st) {
            g.setColor(new Color(225, 225, 225)); g.setStroke(new BasicStroke(0.75f));
            g.draw(new Line2D.Double(plot.getX(), py(v), plot.getMaxX(), py(v)));
            String s = axisFormat.format(Math.abs(v) < st * 1e-6 ? 0 : v);
            text(g, f, Color.DARK_GRAY, s, plot.getX() - 6 - m.stringWidth(s), py(v) + m.getAscent() / 2.0 - 1);
        }
        g.setColor(new Color(150, 150, 150)); g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(plot.getX(), plot.getMaxY(), plot.getMaxX(), plot.getMaxY()));
        if (!none) monthTicks(g, f, m);

        Shape clip = g.getClip();
        g.clip(plot);
        for (Level l : levels) {
            g.setColor(l.color()); g.setStroke(new BasicStroke(1f));
            g.draw(new Line2D.Double(plot.getX(), py(l.value()), plot.getMaxX(), py(l.value())));
        }
        for (Series s : series) {
            Path2D p = new Path2D.Double();
            for (var e : s.points.entrySet()) {
                if (p.getCurrentPoint() == null) p.moveTo(px(e.getKey()), py(e.getValue())); else p.lineTo(px(e.getKey()), py(e.getValue()));
            }
            g.setColor(s.color); g.setStroke(stroke(s.dashed));
            g.draw(p);
        }
        for (DateLine d : dateLines) {
            g.setColor(d.color());
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
            g.draw(new Line2D.Double(px(d.serial()), plot.getY(), px(d.serial()), plot.getMaxY()));
        }
        g.setClip(clip);
        FontMetrics sm = g.getFontMetrics(sf);
        for (Level l : levels) if (l.label() != null) label(g, sf, sm, l.color(), l.label(), plot.getX() + 3, py(l.value()) - 3 - sm.getDescent());
        for (DateLine d : dateLines)
            label(g, sf, sm, d.color(), d.label(), px(d.serial()) - 4 - sm.stringWidth(d.label()), d.atTop() ? plot.getY() + sm.getAscent() + 2 : plot.getMaxY() - 5);
        g.dispose();
    }

    private void monthTicks(Graphics2D g, Font f, FontMetrics m) {
        LocalDate first = Xl.toDate(Math.floor(x0)).withDayOfMonth(1).plusMonths(1);
        double perMonth = plot.getWidth() / ((x1 - x0) / 30.44);
        int every = 1;
        for (int e : new int[]{1, 2, 3, 6, 12, 24, 60}) { every = e; if (perMonth * e >= m.stringWidth("Mmm 2026") + 14) break; }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US);
        for (LocalDate d = first; Xl.serial(d) <= x1; d = d.plusMonths(1)) {
            if ((d.getMonthValue() - 1 + 12 * d.getYear()) % every != 0) continue;
            double tx = px(Xl.serial(d));
            g.setColor(new Color(150, 150, 150));
            g.draw(new Line2D.Double(tx, plot.getMaxY(), tx, plot.getMaxY() + 3));
            String s = fmt.format(d);
            double sx = tx - m.stringWidth(s) / 2.0;
            if (sx + m.stringWidth(s) > plot.getMaxX() + 10) continue;
            text(g, f, Color.DARK_GRAY, s, sx, plot.getMaxY() + 5 + m.getAscent());
        }
    }

    private static Stroke stroke(boolean dashed) {
        return dashed ? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 4f}, 0f)
                : new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }
    private static void text(Graphics2D g, Font f, Color c, String s, double x, double y) { g.setFont(f); g.setColor(c); g.drawString(s, (float) x, (float) y); }
    private static void label(Graphics2D g, Font f, FontMetrics m, Color c, String s, double x, double y) {
        g.setColor(new Color(255, 255, 255, 200));
        g.fill(new Rectangle2D.Double(x - 1, y - m.getAscent(), m.stringWidth(s) + 2, m.getHeight()));
        text(g, f, c, s, x, y);
    }

    /** The values nearest the pointer, for a tooltip; null when it is not near a line. */
    String tip(double mx, double my) {
        if (plot == null || !plot.contains(mx, my)) return null;
        String best = null; double dist = 10;
        for (Series s : series) for (var e : s.points.entrySet()) {
            double d = Math.hypot(px(e.getKey()) - mx, py(e.getValue()) - my);
            if (d < dist) { dist = d; best = s.name + "  ·  " + Fmt.date(e.getKey()) + "  ·  " + tipFormat.format(e.getValue()); }
        }
        return best;
    }
}
