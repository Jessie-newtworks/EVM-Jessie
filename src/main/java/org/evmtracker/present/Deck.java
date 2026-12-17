package org.evmtracker.present;

import org.evmtracker.calc.Grid;
import org.evmtracker.present.Canvas.Align;
import org.evmtracker.ui.Charts;
import org.evmtracker.ui.Fmt;
import org.evmtracker.ui.Thresholds;
import org.evmtracker.ui.Thresholds.Level;
import org.jfree.chart.JFreeChart;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The monthly PMO slides: a portfolio summary of every tracker in a folder, then two slides per contract
 * (status with the Enclosure (4) thresholds and the PM's commentary, then the earned value and CPI/SPI trends).
 */
public final class Deck {
    private Deck() {}

    public interface Slide { void draw(Canvas c, int page, int pages); }

    static final Color NAVY = new Color(31, 56, 100), INK = new Color(35, 35, 35), GRAY = new Color(105, 105, 105),
            TILE = new Color(244, 246, 249), LINE = new Color(215, 220, 228), ZEBRA = new Color(248, 249, 251),
            GREEN = new Color(46, 125, 50), RED = new Color(198, 40, 40), AMBER = new Color(222, 140, 0), NA = new Color(150, 150, 150),
            SUB = new Color(205, 218, 238);
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("MMMM d, yyyy");
    private static final int ROWS_PER_PAGE = 17;

    public static Color color(Level l) { return l == Level.RED ? RED : l == Level.AMBER ? AMBER : l == Level.GREEN ? GREEN : NA; }
    static String word(Level l) { return l == Level.RED ? "RED" : l == Level.AMBER ? "AMBER" : l == Level.GREEN ? "GREEN" : "N/A"; }

    public static List<Slide> forContract(Summary s) {
        List<Slide> out = new ArrayList<Slide>();
        if (s.engine == null) return out;
        out.add(new Status(s));
        out.add(new Trends(s));
        return out;
    }

    public static List<Slide> forPortfolio(String folder, List<Summary> all) {
        List<Slide> out = new ArrayList<Slide>();
        int pages = Math.max(1, (all.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
        for (int i = 0; i < pages; i++)
            out.add(new Portfolio(folder, all.subList(i * ROWS_PER_PAGE, Math.min(all.size(), (i + 1) * ROWS_PER_PAGE)), all, i + 1, pages));
        for (Summary s : all) out.addAll(forContract(s));
        return out;
    }

    // ---------- shared pieces ----------

    static void header(Canvas c, String title, String sub, Level level, String levelText) {
        c.rect(0, 0, Canvas.W, 66, NAVY, null);
        c.text(28, 8, 740, 32, title, 22, true, Color.WHITE, Align.LEFT);
        c.text(28, 40, 740, 18, sub, 11.5, false, SUB, Align.LEFT);
        if (level != null) {
            c.rect(796, 18, 136, 30, color(level), null);
            c.text(796, 18, 136, 30, levelText, 13, true, Color.WHITE, Align.CENTER);
        }
    }

    static void footer(Canvas c, String left, int page, int pages) {
        c.rect(28, 512, 904, 0.75, LINE, null);
        c.text(28, 516, 760, 16, left, 8.5, false, GRAY, Align.LEFT);
        c.text(800, 516, 132, 16, page + " / " + pages, 8.5, false, GRAY, Align.RIGHT);
    }

    static String generated(Summary s) {
        return s.file.getName() + "  ·  generated " + LocalDate.now().format(TODAY) + " by the Contract Performance Tracker app"
                + (s.unsaved ? "  ·  INCLUDES UNSAVED CHANGES" : "");
    }

    static String title(Summary s) { return s.contract + (s.description.isEmpty() ? "" : "  ·  " + s.description); }

    static String sub(Summary s) {
        StringBuilder b = new StringBuilder(s.type);
        if (!s.customer.isEmpty()) b.append("  ·  ").append(s.customer);
        if (!s.pm.isEmpty()) b.append("  ·  PM ").append(s.pm);
        b.append("  ·  ").append(s.dataDate == 0 ? "nothing reported yet" : "data date " + Fmt.date(s.dataDate));
        return b.toString();
    }

    static void tile(Canvas c, double x, double y, double w, double h, String label, String value, String note, Color valueColor) {
        c.rect(x, y, w, h, TILE, null);
        c.rect(x, y, 4, h, valueColor == INK ? LINE : valueColor, null);
        c.text(x + 14, y + 7, w - 22, 14, label, 9.5, true, GRAY, Align.LEFT);
        c.text(x + 14, y + 22, w - 22, 30, value, 21, true, valueColor, Align.LEFT);
        c.text(x + 14, y + 53, w - 22, 14, note, 9.5, false, GRAY, Align.LEFT);
    }

    static Level level(Summary s, String measure) {
        for (Thresholds.Result r : s.thresholds) if (r.measure.equals(measure)) return r.level;
        return Level.NA;
    }

    // ---------- portfolio ----------

    static final class Portfolio implements Slide {
        final String folder; final List<Summary> rows, all; final int part, parts;
        Portfolio(String folder, List<Summary> rows, List<Summary> all, int part, int parts) {
            this.folder = folder; this.rows = rows; this.all = all; this.part = part; this.parts = parts;
        }

        @Override public void draw(Canvas c, int page, int pages) {
            int red = 0, amber = 0, green = 0, bad = 0;
            for (Summary s : all) {
                if (s.engine == null) bad++;
                else if (s.overall == Level.RED) red++;
                else if (s.overall == Level.AMBER) amber++;
                else green++;
            }
            header(c, "Portfolio summary" + (parts > 1 ? " (" + part + " of " + parts + ")" : ""),
                    folder + "  ·  " + all.size() + " tracker" + (all.size() == 1 ? "" : "s") + "  ·  " + LocalDate.now().format(TODAY)
                            + "  ·  " + red + " red, " + amber + " amber, " + green + " green" + (bad > 0 ? ", " + bad + " not readable" : ""), null, null);
            String[] head = {"Contract", "Type", "PM", "Data date", "BAC", "EAC w/ reserve", "VAC", "CPI", "SPI", "Forecast finish", "Status"};
            double[] w = {168, 86, 96, 66, 84, 88, 80, 42, 42, 72, 80};
            Align[] al = {Align.LEFT, Align.LEFT, Align.LEFT, Align.CENTER, Align.RIGHT, Align.RIGHT, Align.RIGHT, Align.CENTER, Align.CENTER, Align.CENTER, Align.CENTER};
            double y = 82, rh = 24;
            c.rect(28, y, 904, rh, NAVY, null);
            double x = 28;
            for (int i = 0; i < head.length; i++) { c.text(x + 5, y, w[i] - 10, rh, head[i], 9.5, true, Color.WHITE, al[i]); x += w[i]; }
            y += rh;
            int n = 0;
            for (Summary s : rows) {
                if (n++ % 2 == 1) c.rect(28, y, 904, rh, ZEBRA, null);
                x = 28;
                if (s.engine == null) {
                    c.text(x + 5, y, w[0] - 10, rh, s.file.getName(), 9.5, true, INK, Align.LEFT);
                    c.text(x + w[0] + 5, y, 904 - w[0] - 10, rh, "Could not read this file: " + s.error, 9.5, false, RED, Align.LEFT);
                } else {
                    String[] v = {s.contract, s.type, s.pm, s.dataDate == 0 ? "none" : Fmt.date(s.dataDate), Fmt.money(s.bac), Fmt.money(s.eac),
                            Fmt.money(s.vac), s.hasCpi ? Fmt.idx(s.cpi) : "n/a", s.hasSpi ? Fmt.idx(s.spi) : "n/a", Fmt.date(s.finish), ""};
                    Color[] col = {INK, INK, INK, INK, INK, INK, s.vac < 0 ? RED : GREEN, s.hasCpi ? color(level(s, "CPI")) : GRAY,
                            s.hasSpi ? color(level(s, "SPI")) : GRAY, s.hasDaysLate && s.daysLate > 0 ? RED : INK, INK};
                    for (int i = 0; i < v.length - 1; i++) { c.text(x + 5, y, w[i] - 10, rh, v[i], 9.5, i == 0, col[i], al[i]); x += w[i]; }
                    c.rect(x + 6, y + 4, w[10] - 12, rh - 8, color(s.overall), null);
                    int cnt = s.overall == Level.RED ? s.reds : s.overall == Level.AMBER ? s.ambers : 0;
                    c.text(x + 6, y + 4, w[10] - 12, rh - 8, word(s.overall) + (cnt > 0 ? " · " + cnt : ""), 9, true, Color.WHITE, Align.CENTER);
                }
                c.rect(28, y + rh, 904, 0.5, LINE, null);
                y += rh;
            }
            c.text(28, 486, 904, 22, "Status is the worst of the procedure's Enclosure (4) thresholds; the number is how many measures are at that level. "
                    + "EAC and VAC include the management reserve. Each contract's slides follow.", 9, false, GRAY, Align.LEFT);
            footer(c, "Generated " + LocalDate.now().format(TODAY) + " by the Contract Performance Tracker app from " + folder, page, pages);
        }
    }

    // ---------- contract status ----------

    static final class Status implements Slide {
        final Summary s;
        Status(Summary s) { this.s = s; }

        @Override public void draw(Canvas c, int page, int pages) {
            Grid d = s.engine.detail.g;
            int cnt = s.overall == Level.RED ? s.reds : s.overall == Level.AMBER ? s.ambers : 0;
            header(c, title(s), sub(s), s.overall, word(s.overall) + (cnt > 0 ? "  ·  " + cnt : ""));
            double tw = (904 - 3 * 12) / 4.0, th = 72;
            double[] xs = {28, 28 + tw + 12, 28 + 2 * (tw + 12), 28 + 3 * (tw + 12)};
            double y1 = 82, y2 = 82 + th + 10;
            String cpFee = s.cp ? "Cost + fee" : "";
            tile(c, xs[0], y1, tw, th, "CURRENT CONTRACT VALUE", Fmt.money(s.contractValue), "Initial " + Fmt.money(d.num("B6")) + " + mods " + Fmt.money(d.num("B7")), INK);
            tile(c, xs[1], y1, tw, th, "BUDGET AT COMPLETION (BAC)", Fmt.money(s.bac), cpFee.isEmpty() ? "Current budget" : cpFee, INK);
            tile(c, xs[2], y1, tw, th, "ACTUAL COST TO DATE", Fmt.money(s.ac), Fmt.pct(d.num("B36")) + " of budget spent", INK);
            tile(c, xs[3], y1, tw, th, "EAC WITH RESERVE", Fmt.money(s.eac), "No reserve " + Fmt.money(d.num("B261")), INK);
            tile(c, xs[0], y2, tw, th, "VAC WITH RESERVE", Fmt.money(s.vac), s.vacPct == 0 ? "" : Fmt.pct(Math.abs(s.vacPct)) + (s.vac >= 0 ? " under budget" : " over budget"),
                    color(level(s, "VAC with the reserve, % of budget")));
            tile(c, xs[1], y2, tw, th, "COST PERFORMANCE (CPI)", s.hasCpi ? Fmt.idx(s.cpi) : "n/a", "CV " + Fmt.money(d.num("B37")), s.hasCpi ? color(level(s, "CPI")) : GRAY);
            tile(c, xs[2], y2, tw, th, "SCHEDULE PERFORMANCE (SPI)", s.hasSpi ? Fmt.idx(s.spi) : "n/a", "SV " + Fmt.money(d.num("B38")), s.hasSpi ? color(level(s, "SPI")) : GRAY);
            String late = !s.hasDaysLate ? "" : s.daysLate > 0 ? (long) s.daysLate + " days after the PoP end" : s.daysLate < 0 ? (long) -s.daysLate + " days before the PoP end" : "On the PoP end";
            tile(c, xs[3], y2, tw, th, "FORECAST FINISH", s.finish == 0 ? "n/a" : Fmt.date(s.finish), late, s.hasDaysLate && s.daysLate > 0 ? RED : INK);

            double top = y2 + th + 16;
            c.text(28, top, 440, 16, "MANAGEMENT THRESHOLDS", 10.5, true, NAVY, Align.LEFT);
            c.rect(28, top + 18, 440, 0.75, LINE, null);
            double y = top + 23;
            double rh = Math.min(18, (506 - y) / Math.max(1, s.thresholds.size()));
            for (Thresholds.Result r : s.thresholds) {
                c.ellipse(30, y + rh / 2 - 4.5, 9, 9, color(r.level));
                c.text(46, y, 262, rh, r.measure, 10, false, INK, Align.LEFT);
                c.text(310, y, 158, rh, r.value, 10, true, r.level == Level.RED ? RED : INK, Align.RIGHT);
                y += rh;
            }

            double rx = 492, rw = 440;
            int k = s.engine.timeline.asOf;
            c.text(rx, top, rw, 16, "PM COMMENTARY" + (k > 0 ? "  ·  period " + k : ""), 10.5, true, NAVY, Align.LEFT);
            c.rect(rx, top + 18, rw, 0.75, LINE, null);
            String com = s.commentary();
            c.textTop(rx, top + 26, rw, 92, com.isEmpty() ? "No commentary entered on Weekly for this period." : com, 10.5, false, com.isEmpty() ? GRAY : INK, Align.LEFT);
            double y3 = top + 124;
            c.text(rx, y3, rw, 16, "TOP RISK", 10.5, true, NAVY, Align.LEFT);
            String risk = s.topRisk();
            c.textTop(rx, y3 + 20, rw, 36, risk.isEmpty() ? "None entered." : risk + "   (priced risk " + Fmt.money(d.num("B58")) + ")", 10.5, false, risk.isEmpty() ? GRAY : INK, Align.LEFT);
            double y4 = y3 + 60;
            c.text(rx, y4, rw, 16, "NEXT MILESTONE", 10.5, true, NAVY, Align.LEFT);
            String ms = s.milestone();
            c.text(rx, y4 + 18, rw, 18, ms.isEmpty() ? "None entered." : ms + (s.milestoneDate() > 0 ? "  ·  " + Fmt.date(s.milestoneDate()) : ""), 10.5, false, ms.isEmpty() ? GRAY : INK, Align.LEFT);
            String extra = "Pending growth (CRs) " + Fmt.money(d.num("B211"))
                    + (Double.isNaN(s.funds) ? "" : "  ·  " + (s.tm ? "ceiling" : "funds / cost limit") + " consumed " + Fmt.pct(s.funds));
            c.text(rx, 488, rw, 18, extra, 10, false, GRAY, Align.LEFT);
            footer(c, generated(s), page, pages);
        }
    }

    // ---------- contract trends ----------

    static final class Trends implements Slide {
        final Summary s;
        private BufferedImage ev, idx;
        Trends(Summary s) { this.s = s; }

        @Override public void draw(Canvas c, int page, int pages) {
            header(c, title(s), sub(s) + "  ·  trends", null, null);
            double w = 446, h = 392;
            if (ev == null) { ev = render(Charts.ev(s.engine), w, h); idx = render(Charts.index(s.engine), w, h); }
            c.image(ev, 28, 80, w, h);
            c.image(idx, 486, 80, w, h);
            Grid d = s.engine.detail.g;
            c.text(28, 478, 904, 28, "BAC " + Fmt.money(s.bac) + "   ·   EAC " + Fmt.money(d.num("B261")) + " without reserve, " + Fmt.money(s.eac) + " with   ·   "
                    + "Management reserve " + Fmt.money(d.num("B77")) + "   ·   Priced risk (outside the EAC) " + Fmt.money(d.num("B58")), 10.5, false, INK, Align.LEFT);
            footer(c, generated(s), page, pages);
        }
    }

    /** Renders a chart at twice the slide size so it stays sharp on a projector and in PowerPoint. */
    static BufferedImage render(JFreeChart ch, double w, double h) {
        int sc = 2;
        BufferedImage img = new BufferedImage((int) w * sc, (int) h * sc, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.scale(sc, sc);
        ch.setBackgroundPaint(Color.WHITE);
        ch.draw(g, new Rectangle2D.Double(0, 0, w, h));
        g.dispose();
        return img;
    }
}
