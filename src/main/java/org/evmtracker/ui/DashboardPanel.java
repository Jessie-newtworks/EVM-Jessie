package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Grid;
import org.evmtracker.calc.Timeline;
import org.evmtracker.model.Project;
import org.evmtracker.present.Deck;
import org.jfree.chart.ChartPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The Dashboard: overall status, contract, earned value to date, the outlook, reserve, fee and profit, thresholds
 * and charts. After an edit the figures are updated in the components already on screen (no flicker, the scroll
 * position stays); the page is only rebuilt when its shape changes, such as a different contract type.
 */
public class DashboardPanel extends JPanel implements ProjectContext.Listener {
    private static final Color GRAY = new Color(110, 110, 110), GREEN = new Color(46, 125, 50), RED = new Color(198, 40, 40),
            AMBER = new Color(240, 170, 0), TILE_BG = new Color(247, 248, 250), TILE_EDGE = new Color(170, 180, 195);
    private final ProjectContext ctx;
    private final JPanel body = new Body();

    // what is on screen now, reused by the next update
    private final JLabel badge = new JLabel(), title = new JLabel(), sub = new JLabel();
    private final List<JLabel> sections = new ArrayList<>();
    private final List<Tile> tiles = new ArrayList<>();
    private JPanel thresholdGrid;
    private ChartPanel evChart, indexChart;
    private String shape;

    // the figures being laid out by build()
    private final List<Object> parts = new ArrayList<>();

    public DashboardPanel(ProjectContext ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(8, 8, 8, 8));
        body.setBackground(Color.WHITE);
        JScrollPane sp = new JScrollPane(body, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setBorder(BorderFactory.createEmptyBorder());
        add(sp, BorderLayout.CENTER);
        badge.setOpaque(true);
        badge.setForeground(Color.WHITE);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, 15f));
        badge.setBorder(new EmptyBorder(4, 12, 4, 12));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        ctx.listen(this);
        build();
    }

    @Override public void recalculated(boolean structural) { build(); }

    /** A tile: what it measures, the figure, a note under it. */
    static final class TileSpec {
        final String label, value, note;
        Boolean favorable;
        TileSpec(String l, String v, String n) { label = l; value = v; note = n; }
    }

    private void build() {
        parts.clear();
        Engine e = ctx.engine;
        Grid d = e.detail.g;
        Project p = ctx.project;
        Timeline t = e.timeline;
        boolean cp = p.isCp(), ffp = p.isFfp(), tm = p.isTm();

        String title = "Contract Performance  —  " + (empty(p.contractNo) && empty(p.description) ? "(not set up yet)"
                : str(p.contractNo) + (empty(p.description) ? "" : "  ·  " + p.description));
        String titleText = "Contract Performance  —  " + (empty(p.contractNo) && empty(p.description) ? "(not set up yet)"
                : str(p.contractNo) + (empty(p.description) ? "" : "  ·  " + p.description));
        String subText = str(p.contractType) + (empty(p.customer) ? "" : "  ·  " + p.customer) + (empty(p.projectManager) ? "" : "  ·  PM " + p.projectManager)
                + (t.lastRep == 0 ? "  ·  Nothing reported on Weekly yet" : "  ·  Data date " + Fmt.date(t.dataDate) + " (period " + t.asOf + ")")
                + (empty(p.projectStatus) ? "" : "  ·  " + p.projectStatus);
        if (d.n("B224") > 0) subText += "     PRELIMINARY NUMBERS IN " + (int) d.n("B224") + " WEEK" + (d.n("B224") > 1 ? "S" : "");
        if (t.asOf != t.lastRep) subText += "     LOOKING BACK: latest reported period is " + t.lastRep;

        section("CONTRACT");
        row(
                tile("INITIAL CONTRACT VALUE", Fmt.money(d.num("B6")), ffp ? "Firm fixed price at award" : tm ? "Ceiling price at award" : "Estimated cost + fixed fee at award"),
                tile("MODS LOGGED", Fmt.excel(d.num("B7"), "+$#,##0;-$#,##0;$0"), Math.abs(d.num("B9")) >= 0.5 ? Fmt.money(d.num("B9")) + " dated after the data date" : "Price, cost, ceiling and fee mods"),
                tile("CURRENT CONTRACT VALUE", Fmt.money(d.num("B8")), "Initial + mods"),
                tile(ffp ? "FIRM FIXED PRICE IN FORCE" : tm ? "CEILING PRICE IN FORCE" : "ESTIMATED COST IN FORCE",
                        Fmt.money(ffp ? d.n("B11") : tm ? d.n("B14") : d.n("B12")), cp ? "+ fixed fee " + Fmt.money(d.n("B167")) : "At the data date"),
                tile("PENDING GROWTH (CRs)", Fmt.money(d.num("B211")), (int) d.num("B204") + " cost-impact CRs · " + Fmt.money(d.num("B207")) + " approved"),
                tile("PERIOD OF PERFORMANCE END", t.popEnd == 0 ? "not set" : Fmt.date(t.popEnd), daysLeft(t)));

        section("EARNED VALUE  ·  TO DATE (ACTUAL)");
        row(
                tile("CURRENT BUDGET (BAC)", Fmt.money(cp ? d.num("B237") : t.bac), "Initial " + Fmt.money(cp ? d.num("B246") : t.bac0) + (cp ? " · cost + fee" : "")),
                tile("PLANNED VALUE (PV)", Fmt.money(d.num("B31")), Fmt.pct(d.num("B34")) + " of budget planned by now"),
                tile("EARNED VALUE (EV)", Fmt.money(d.num("B32")), Fmt.pct(d.num("B35")) + " of budget earned"),
                tile("ACTUAL COST (AC)", Fmt.money(d.num("B33")), Fmt.pct(d.num("B36")) + " of budget spent" + (d.num("B41") > 0 ? " · " + Fmt.excel(d.num("B41"), "#,##0") + " hours" : "")),
                colored(tile("COST VARIANCE (CV = EV − AC)", Fmt.money(d.num("B37")), d.num("B33") == 0 ? "No cost reported yet" : "CPI " + Fmt.idx(d.num("B39"))), d.num("B37") >= 0),
                colored(tile("SCHEDULE VARIANCE (SV = EV − PV)", Fmt.money(d.num("B38")), d.num("B31") == 0 ? "Nothing planned by now" : "SPI " + Fmt.idx(d.num("B40"))), d.num("B38") >= 0));

        section("EARNED VALUE  ·  PROJECTED (TO GO AND AT COMPLETION)   —   left = no reserve, right = with reserve");
        long left = 0;
        for (String s : e.forecast.source) if ("Budget left".equals(s)) left++;
        row(
                tile("ETC · UNCOMMITTED WORK", Fmt.money(d.num("B53")), left > 0 ? "Placeholder: " + left + " of " + t.nWork + " lines not forecast" : "Forecast of work not yet on order"),
                tile("+ OPEN COMMITMENTS", Fmt.money(d.num("B52")), "On order, not yet in actual cost"),
                tile("ETC WITH COMMITMENTS", Fmt.money(d.num("B254")) + "  |  " + Fmt.money(d.num("C254")), "No reserve  |  With reserve"),
                tile(cp ? "EAC · COST + FEE" : "ESTIMATE AT COMPLETION (EAC)", Fmt.money(d.num("B261")) + "  |  " + Fmt.money(d.num("C261")), "No reserve  |  With reserve"),
                colored(tile("VARIANCE AT COMPLETION (VAC)", Fmt.money(d.num("B263")) + "  |  " + Fmt.money(d.num("C263")),
                        d.n("B262") == 0 ? "" : Fmt.pct(Math.abs(d.num("C263")) / d.num("B262")) + (d.num("C263") >= 0 ? " under" : " over") + " with reserve"), d.num("C263") >= 0),
                tile("FORECAST FINISH", Fmt.date(d.num("B65")), d.isNum("B67") ? (d.num("B67") > 0 ? (long) d.num("B67") + " days late" : d.num("B67") < 0 ? (long) -d.num("B67") + " days early" : "on the PoP end") : ""));

        section("FINANCE  ·  RESERVE, FEE AND PROFIT");
        row(
                tile(d.isNum("B71") ? "MANAGEMENT RESERVE (" + Fmt.pct(d.num("B71")) + ")" : "MANAGEMENT RESERVE · FACTOR NOT SET",
                        Fmt.money(d.num("B73")) + "  +  " + Fmt.money(d.num("B75")), "Accrued + estimated = " + Fmt.money(d.num("B77"))),
                tile(cp ? "FEE EARNED TO DATE" : "PROFIT TO DATE", Fmt.money(cp ? d.num("B169") : d.num("B175")),
                        cp ? (d.n("B167") > 0 ? Fmt.pct(d.num("B169") / d.num("B167")) + " of the fixed fee earned" : "No fixed fee in force")
                                : (d.isNum("B176") ? Fmt.pct(d.num("B176")) + " of revenue to date" : "No revenue recognized yet")),
                tile(cp ? "PROJECTED FEE, LESS ANY OVERRUN" : ffp ? "PROJECTED PROFIT AT COMPLETION" : "PROJECTED PROFIT",
                        d.isNum("B266") ? Fmt.money(d.num("B266")) + "  |  " + Fmt.money(d.num("C266")) : "n/a", "No reserve  |  With reserve"),
                tile(ffp ? "PROFIT IF EVERY PRICED RISK HAPPENS" : tm ? "CEILING LESS EAC" : "CONTRACT VALUE LESS EAC · NOT PROFIT",
                        Fmt.money(ffp ? d.num("B272") : d.num("B269")) + "  |  " + Fmt.money(ffp ? d.num("C272") : d.num("C269")), "Priced risk " + Fmt.money(d.num("B58"))),
                tile("FINANCE BOOKED EAC", d.n("B60") == 0 ? "none" : Fmt.money(d.num("B60")),
                        d.n("B60") == 0 ? "No Finance EAC booked on Weekly" : Fmt.money(Math.abs(d.n("C273"))) + (d.n("C273") > 0 ? " above" : " below") + " EAC with reserve + risk"),
                tile(ffp ? "REVENUE RECOGNIZED TO DATE" : tm ? "CEILING CONSUMED" : "FUNDS / COST LIMIT CONSUMED",
                        ffp ? Fmt.money(d.num("B164")) : d.isNum("B187") ? Fmt.pct(d.num("B187")) : "n/a",
                        ffp ? str(p.ffpRevenueMethod) + " method" : "Notification test: " + d.text("B195")));

        section("MANAGEMENT THRESHOLDS  ·  procedure Enclosure (4) defaults");
        List<Thresholds.Result> rs = Thresholds.evaluate(e, LocalDate.now());
        render(titleText, subText, rs, e);
    }

    // ---------- laying out (first time) or updating (after an edit) ----------

    private void render(String titleText, String subText, List<Thresholds.Result> rs, Engine e) {
        StringBuilder sh = new StringBuilder();
        for (Object o : parts) sh.append(o instanceof String ? "S" : ((List<?>) o).size()).append(',');
        String newShape = sh.toString();
        if (!newShape.equals(shape)) layoutFresh();
        shape = newShape;

        int reds = 0, ambers = 0;
        for (Thresholds.Result r : rs) { if (r.level == Thresholds.Level.RED) reds++; else if (r.level == Thresholds.Level.AMBER) ambers++; }
        Thresholds.Level overall = reds > 0 ? Thresholds.Level.RED : ambers > 0 ? Thresholds.Level.AMBER : Thresholds.Level.GREEN;
        badge.setText(reds > 0 ? "RED · " + reds : ambers > 0 ? "AMBER · " + ambers : "GREEN");
        badge.setBackground(Deck.color(overall));
        badge.setToolTipText("<html>Overall status from the management thresholds below:<br>"
                + reds + " red, " + ambers + " amber. Hover a threshold for its rule.</html>");
        title.setText(titleText);
        sub.setText(subText);

        int si = 0, ti = 0;
        for (Object o : parts) {
            if (o instanceof String) { sections.get(si++).setText((String) o); continue; }
            for (Object t : (List<?>) o) tiles.get(ti++).show((TileSpec) t);
        }

        thresholdGrid.removeAll();
        for (Thresholds.Result r : rs) thresholdGrid.add(chip(r));
        thresholdGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, thresholdGrid.getPreferredSize().height));

        evChart.setChart(Charts.ev(e));
        indexChart.setChart(Charts.index(e));
        body.revalidate();
        body.repaint();
    }

    private void layoutFresh() {
        body.removeAll();
        sections.clear();
        tiles.clear();
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        head.setOpaque(false);
        head.add(badge);
        head.add(Box.createHorizontalStrut(12));
        head.add(title);
        body.add(left(head));
        body.add(Box.createVerticalStrut(2));
        body.add(left(sub));
        body.add(Box.createVerticalStrut(4));
        for (Object o : parts) {
            if (o instanceof String) {
                body.add(Box.createVerticalStrut(10));
                JLabel l = new JLabel();
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
                l.setForeground(new Color(60, 60, 60));
                l.setBorder(new MatteBorder(0, 0, 1, 0, new Color(200, 200, 200)));
                sections.add(l);
                body.add(left(l));
                body.add(Box.createVerticalStrut(4));
                continue;
            }
            List<?> row = (List<?>) o;
            TileRow r = new TileRow();
            for (int i = 0; i < row.size(); i++) { Tile t = new Tile(); tiles.add(t); r.add(t); }
            body.add(r);
        }
        thresholdGrid = new JPanel(new GridLayout(0, 3, 6, 4));
        thresholdGrid.setOpaque(false);
        thresholdGrid.setAlignmentX(LEFT_ALIGNMENT);
        body.add(thresholdGrid);

        JLabel cs = new JLabel("CHARTS");
        cs.setFont(cs.getFont().deriveFont(Font.BOLD, 12f));
        cs.setForeground(new Color(60, 60, 60));
        cs.setBorder(new MatteBorder(0, 0, 1, 0, new Color(200, 200, 200)));
        body.add(Box.createVerticalStrut(10));
        body.add(left(cs));
        body.add(Box.createVerticalStrut(4));
        JPanel charts = new JPanel(new GridLayout(1, 2, 8, 8));
        charts.setBackground(Color.WHITE);
        evChart = new ChartPanel(null);
        indexChart = new ChartPanel(null);
        charts.add(evChart);
        charts.add(indexChart);
        charts.setAlignmentX(LEFT_ALIGNMENT);
        charts.setPreferredSize(new Dimension(600, 340));
        charts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 360));
        body.add(charts);
    }

    // ---------- the pieces ----------

    private static String str(String s) { return s == null ? "" : s; }
    private static boolean empty(String s) { return s == null || s.isEmpty(); }
    private static String daysLeft(Timeline t) {
        if (t.popStart == 0) return "Type the dates on Setup";
        String s = "Started " + Fmt.date(t.popStart);
        if (t.popEnd == 0 || t.dataDate == 0) return s;
        return s + (t.popEnd >= t.dataDate ? "  ·  " + (long) (t.popEnd - t.dataDate) + " days left" : "  ·  " + (long) (t.dataDate - t.popEnd) + " days past");
    }

    private void section(String s) { parts.add(s); }
    private void row(TileSpec... specs) { parts.add(java.util.Arrays.asList(specs)); }
    private static TileSpec tile(String label, String value, String note) { return new TileSpec(label, value, note); }
    private static TileSpec colored(TileSpec t, boolean favorable) { t.favorable = favorable; return t; }

    private static JComponent left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        p.setOpaque(false);
        p.add(c);
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    /** A threshold as a tinted chip: dot and text in the level's color, the rule on hover. */
    private static JComponent chip(Thresholds.Result r) {
        Color c = r.level == Thresholds.Level.RED ? RED : r.level == Thresholds.Level.AMBER ? AMBER.darker()
                : r.level == Thresholds.Level.GREEN ? GREEN : GRAY;
        JLabel l = new JLabel("●  " + r.measure + ":  " + r.value);
        l.setForeground(c);
        l.setOpaque(true);
        l.setBackground(new Color(c.getRed(), c.getGreen(), c.getBlue(), 22));
        l.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 3, 0, 0, c), new EmptyBorder(3, 8, 3, 8)));
        l.setToolTipText(r.rule);
        return l;
    }

    /** One tile on screen. */
    private static final class Tile extends JPanel {
        final JLabel a = new JLabel(), b = new JLabel(), c = new JLabel();
        Tile() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(TILE_BG);
            setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 3, 0, 0, TILE_EDGE), new EmptyBorder(6, 8, 6, 8)));
            a.setFont(a.getFont().deriveFont(Font.BOLD, 10f));
            a.setForeground(GRAY);
            b.setFont(b.getFont().deriveFont(Font.BOLD, 17f));
            c.setFont(c.getFont().deriveFont(10f));
            c.setForeground(GRAY);
            add(a); add(b); add(c);
        }
        void show(TileSpec t) {
            a.setText(t.label);
            b.setText(t.value);
            c.setText(t.note == null || t.note.isEmpty() ? " " : t.note);
            b.setForeground(t.favorable == null ? Color.BLACK : t.favorable ? GREEN : RED);
            setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 3, 0, 0, t.favorable == null ? TILE_EDGE : t.favorable ? GREEN : RED),
                    new EmptyBorder(6, 8, 6, 8)));
            setToolTipText("<html>" + t.label + "<br>" + t.value + "<br>" + t.note + "</html>");
        }
    }

    /** A row of tiles: six across on a wide window, three across (two lines) when narrower, so no tile is cut off. */
    private static final class TileRow extends JPanel {
        private static final int TILE_H = 66, GAP = 8;
        TileRow() { setOpaque(false); setAlignmentX(LEFT_ALIGNMENT); }
        private int perLine() {
            int w = getParent() == null ? 0 : getParent().getWidth();
            int n = getComponentCount();
            return w > 0 && w < 1180 && n > 3 ? (n + 1) / 2 : n;
        }
        private int lines() { int per = Math.max(1, perLine()); return (getComponentCount() + per - 1) / per; }
        @Override public Dimension getPreferredSize() { return new Dimension(600, lines() * (TILE_H + GAP)); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        @Override public Dimension getMinimumSize() { return new Dimension(0, getPreferredSize().height); }
        @Override public void doLayout() {
            int per = Math.max(1, perLine()), n = getComponentCount();
            int w = (getWidth() - (per - 1) * GAP) / per;
            for (int i = 0; i < n; i++)
                getComponent(i).setBounds((i % per) * (w + GAP), (i / per) * (TILE_H + GAP), w, TILE_H);
        }
    }

    /** The page tracks the window width (no sideways scrolling), so the tile rows can wrap. */
    private static final class Body extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 32; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
        @Override public void doLayout() {
            // tile rows change height with the width: let BoxLayout see the new heights
            super.doLayout();
        }
    }
}
