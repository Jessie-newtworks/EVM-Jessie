package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Grid;
import org.evmtracker.calc.Timeline;
import org.evmtracker.calc.Xl;
import org.evmtracker.model.Project;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

/** The Dashboard: contract, earned value to date, the outlook, reserve, fee and profit, thresholds and charts. */
public class DashboardPanel extends JPanel implements ProjectContext.Listener {
    private static final Color GRAY = new Color(120, 120, 120), BLUE = new Color(31, 92, 168), ORANGE = new Color(214, 110, 20),
            GREEN = new Color(46, 125, 50), RED = new Color(198, 40, 40), AMBER = new Color(240, 170, 0);
    private final ProjectContext ctx;
    private final JPanel body = new JPanel();

    public DashboardPanel(ProjectContext ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(8, 8, 8, 8));
        body.setBackground(Color.WHITE);
        JScrollPane sp = new JScrollPane(body);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);
        ctx.listen(this);
        build();
    }

    @Override public void recalculated(boolean structural) { build(); }

    private void build() {
        body.removeAll();
        Engine e = ctx.engine;
        Grid d = e.detail.g;
        Project p = ctx.project;
        Timeline t = e.timeline;
        boolean cp = p.isCp(), ffp = p.isFfp(), tm = p.isTm();

        String title = "Contract Performance  —  " + (empty(p.contractNo) && empty(p.description) ? "(not set up yet)"
                : str(p.contractNo) + (empty(p.description) ? "" : "  ·  " + p.description));
        JLabel h = new JLabel(title);
        h.setFont(h.getFont().deriveFont(Font.BOLD, 18f));
        body.add(left(h));
        String sub = str(p.contractType) + (empty(p.customer) ? "" : "  ·  " + p.customer) + (empty(p.projectManager) ? "" : "  ·  PM " + p.projectManager)
                + (t.lastRep == 0 ? "  ·  Nothing reported on Weekly yet" : "  ·  Data date " + Fmt.date(t.dataDate) + " (period " + t.asOf + ")")
                + (empty(p.projectStatus) ? "" : "  ·  " + p.projectStatus);
        if (d.n("B224") > 0) sub += "     PRELIMINARY NUMBERS IN " + (int) d.n("B224") + " WEEK" + (d.n("B224") > 1 ? "S" : "");
        if (t.asOf != t.lastRep) sub += "     LOOKING BACK: latest reported period is " + t.lastRep;
        body.add(left(new JLabel(sub)));
        body.add(Box.createVerticalStrut(8));

        section("CONTRACT");
        body.add(row(
                tile("INITIAL CONTRACT VALUE", Fmt.money(d.num("B6")), ffp ? "Firm fixed price at award" : tm ? "Ceiling price at award" : "Estimated cost + fixed fee at award"),
                tile("MODS LOGGED", Fmt.excel(d.num("B7"), "+$#,##0;-$#,##0;$0"), Math.abs(d.num("B9")) >= 0.5 ? Fmt.money(d.num("B9")) + " dated after the data date" : "Price, cost, ceiling and fee mods"),
                tile("CURRENT CONTRACT VALUE", Fmt.money(d.num("B8")), "Initial + mods"),
                tile(ffp ? "FIRM FIXED PRICE IN FORCE" : tm ? "CEILING PRICE IN FORCE" : "ESTIMATED COST IN FORCE",
                        Fmt.money(ffp ? d.n("B11") : tm ? d.n("B14") : d.n("B12")), cp ? "+ fixed fee " + Fmt.money(d.n("B167")) : "At the data date"),
                tile("PENDING GROWTH (CRs)", Fmt.money(d.num("B211")), (int) d.num("B204") + " cost-impact CRs · " + Fmt.money(d.num("B207")) + " approved"),
                tile("PERIOD OF PERFORMANCE END", t.popEnd == 0 ? "not set" : Fmt.date(t.popEnd), daysLeft(t))));

        section("EARNED VALUE  ·  TO DATE (ACTUAL)");
        body.add(row(
                tile("CURRENT BUDGET (BAC)", Fmt.money(cp ? d.num("B237") : t.bac), "Initial " + Fmt.money(cp ? d.num("B246") : t.bac0) + (cp ? " · cost + fee" : "")),
                tile("PLANNED VALUE (PV)", Fmt.money(d.num("B31")), Fmt.pct(d.num("B34")) + " of budget planned by now"),
                tile("EARNED VALUE (EV)", Fmt.money(d.num("B32")), Fmt.pct(d.num("B35")) + " of budget earned"),
                tile("ACTUAL COST (AC)", Fmt.money(d.num("B33")), Fmt.pct(d.num("B36")) + " of budget spent" + (d.num("B41") > 0 ? " · " + Fmt.excel(d.num("B41"), "#,##0") + " hours" : "")),
                colored(tile("COST VARIANCE (CV = EV − AC)", Fmt.money(d.num("B37")), d.num("B33") == 0 ? "No cost reported yet" : "CPI " + Fmt.idx(d.num("B39"))), d.num("B37") >= 0),
                colored(tile("SCHEDULE VARIANCE (SV = EV − PV)", Fmt.money(d.num("B38")), d.num("B31") == 0 ? "Nothing planned by now" : "SPI " + Fmt.idx(d.num("B40"))), d.num("B38") >= 0)));

        section("EARNED VALUE  ·  PROJECTED (TO GO AND AT COMPLETION)   —   left = no reserve, right = with reserve");
        long left = 0;
        for (String s : e.forecast.source) if ("Budget left".equals(s)) left++;
        body.add(row(
                tile("ETC · UNCOMMITTED WORK", Fmt.money(d.num("B53")), left > 0 ? "Placeholder: " + left + " of " + t.nWork + " lines not forecast" : "Forecast of work not yet on order"),
                tile("+ OPEN COMMITMENTS", Fmt.money(d.num("B52")), "On order, not yet in actual cost"),
                tile("ETC WITH COMMITMENTS", Fmt.money(d.num("B254")) + "  |  " + Fmt.money(d.num("C254")), "No reserve  |  With reserve"),
                tile(cp ? "EAC · COST + FEE" : "ESTIMATE AT COMPLETION (EAC)", Fmt.money(d.num("B261")) + "  |  " + Fmt.money(d.num("C261")), "No reserve  |  With reserve"),
                colored(tile("VARIANCE AT COMPLETION (VAC)", Fmt.money(d.num("B263")) + "  |  " + Fmt.money(d.num("C263")),
                        d.n("B262") == 0 ? "" : Fmt.pct(Math.abs(d.num("C263")) / d.num("B262")) + (d.num("C263") >= 0 ? " under" : " over") + " with reserve"), d.num("C263") >= 0),
                tile("FORECAST FINISH", Fmt.date(d.num("B65")), d.isNum("B67") ? (d.num("B67") > 0 ? (long) d.num("B67") + " days late" : d.num("B67") < 0 ? (long) -d.num("B67") + " days early" : "on the PoP end") : "")));

        section("FINANCE  ·  RESERVE, FEE AND PROFIT");
        body.add(row(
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
                        ffp ? str(p.ffpRevenueMethod) + " method" : "Notification test: " + d.text("B195"))));

        section("MANAGEMENT THRESHOLDS  ·  procedure Enclosure (4) defaults");
        body.add(thresholds(e));

        section("CHARTS");
        JPanel charts = new JPanel(new GridLayout(1, 2, 8, 8));
        charts.setBackground(Color.WHITE);
        charts.add(evChart(e));
        charts.add(indexChart(e));
        charts.setAlignmentX(LEFT_ALIGNMENT);
        charts.setPreferredSize(new Dimension(1200, 340));
        charts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 360));
        body.add(charts);
        body.revalidate();
        body.repaint();
    }

    private static String str(String s) { return s == null ? "" : s; }
    private static boolean empty(String s) { return s == null || s.isEmpty(); }
    private static String daysLeft(Timeline t) {
        if (t.popStart == 0) return "Type the dates on Setup";
        String s = "Started " + Fmt.date(t.popStart);
        if (t.popEnd == 0 || t.dataDate == 0) return s;
        return s + (t.popEnd >= t.dataDate ? "  ·  " + (long) (t.popEnd - t.dataDate) + " days left" : "  ·  " + (long) (t.dataDate - t.popEnd) + " days past");
    }

    private void section(String s) {
        body.add(Box.createVerticalStrut(10));
        JLabel l = new JLabel(s);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
        l.setForeground(new Color(60, 60, 60));
        l.setBorder(new MatteBorder(0, 0, 1, 0, new Color(200, 200, 200)));
        body.add(left(l));
        body.add(Box.createVerticalStrut(4));
    }
    private static JComponent left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height + 4));
        return p;
    }
    private static JPanel row(JComponent... tiles) {
        JPanel r = new JPanel(new GridLayout(1, tiles.length, 8, 0));
        r.setOpaque(false);
        for (JComponent t : tiles) r.add(t);
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        return r;
    }
    private static JPanel tile(String label, String value, String note) {
        JPanel t = new JPanel();
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        t.setBackground(new Color(247, 248, 250));
        t.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 3, 0, 0, new Color(170, 180, 195)), new EmptyBorder(6, 8, 6, 8)));
        JLabel a = new JLabel(label);
        a.setFont(a.getFont().deriveFont(Font.BOLD, 10f));
        a.setForeground(GRAY);
        JLabel b = new JLabel(value);
        b.setFont(b.getFont().deriveFont(Font.BOLD, 17f));
        b.setName("value");
        JLabel c = new JLabel(note);
        c.setFont(c.getFont().deriveFont(10f));
        c.setForeground(GRAY);
        t.add(a); t.add(b); t.add(c);
        t.setToolTipText("<html>" + label + "<br>" + value + "<br>" + note + "</html>");
        return t;
    }
    private static JPanel colored(JPanel tile, boolean favorable) {
        for (Component c : tile.getComponents()) if ("value".equals(c.getName())) c.setForeground(favorable ? GREEN : RED);
        return tile;
    }

    private JComponent thresholds(Engine e) {
        List<Thresholds.Result> rs = Thresholds.evaluate(e, LocalDate.now());
        JPanel grid = new JPanel(new GridLayout(0, 3, 8, 2));
        grid.setOpaque(false);
        for (Thresholds.Result r : rs) {
            JLabel l = new JLabel("●  " + r.measure + ":  " + r.value);
            l.setToolTipText(r.rule);
            l.setForeground(r.level == Thresholds.Level.RED ? RED : r.level == Thresholds.Level.AMBER ? AMBER.darker()
                    : r.level == Thresholds.Level.GREEN ? GREEN : GRAY);
            grid.add(l);
        }
        grid.setAlignmentX(LEFT_ALIGNMENT);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, grid.getPreferredSize().height));
        return grid;
    }

    private static Day day(double serial) {
        LocalDate d = Xl.toDate(serial);
        return new Day(d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    private ChartPanel evChart(Engine e) {
        Timeline t = e.timeline;
        TimeSeries pv = new TimeSeries("PV (plan)"), ev = new TimeSeries("EV (earned)"), ac = new TimeSeries("AC (actual)"), fc = new TimeSeries("Forecast cost (AC + to go)");
        double end = Math.max(t.popEnd, e.forecast.finishInForce);
        for (int k = 1; k <= Project.PERIODS; k++) {
            if (t.pend[k] > end + 7 || t.pend[k] <= 0) break;
            pv.addOrUpdate(day(t.pend[k]), t.pv[k]);
            if (k <= t.asOf) { ev.addOrUpdate(day(t.pend[k]), t.ev[k]); ac.addOrUpdate(day(t.pend[k]), t.ac[k]); }
        }
        if (t.asOf > 0) {
            double run = t.ac[t.asOf];
            fc.addOrUpdate(day(t.pend[t.asOf]), run);
            for (int k = t.asOf + 1; k <= Project.PERIODS; k++) {
                if (e.forecast.cost[k] == 0 && k > e.forecast.spreadEnd) break;
                run += e.forecast.cost[k];
                fc.addOrUpdate(day(t.pend[k]), run);
            }
        }
        TimeSeriesCollection ds = new TimeSeriesCollection();
        ds.addSeries(pv); ds.addSeries(ev); ds.addSeries(ac); ds.addSeries(fc);
        JFreeChart ch = ChartFactory.createTimeSeriesChart("Earned value — cost before the reserve ($)", null, null, ds, true, true, false);
        XYPlot plot = ch.getXYPlot();
        style(plot, new Color[]{GRAY, BLUE, ORANGE, new Color(240, 160, 90)});
        ((XYLineAndShapeRenderer) plot.getRenderer()).setSeriesStroke(3, new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 4f}, 0f));
        ValueMarker bac = new ValueMarker(t.bac);
        bac.setPaint(Color.DARK_GRAY);
        bac.setLabel("BAC " + Fmt.money(t.bac));
        bac.setLabelAnchor(org.jfree.chart.ui.RectangleAnchor.TOP_LEFT);
        bac.setLabelTextAnchor(org.jfree.chart.ui.TextAnchor.BOTTOM_LEFT);
        plot.addRangeMarker(bac);
        return new ChartPanel(ch);
    }

    private ChartPanel indexChart(Engine e) {
        Timeline t = e.timeline;
        TimeSeries cpi = new TimeSeries("CPI"), spi = new TimeSeries("SPI");
        for (int k = 1; k <= t.asOf; k++) {
            if (t.ac[k] > 0) cpi.addOrUpdate(day(t.pend[k]), t.cpi[k]);
            if (t.pv[k] > 0) spi.addOrUpdate(day(t.pend[k]), t.spi[k]);
        }
        TimeSeriesCollection ds = new TimeSeriesCollection();
        ds.addSeries(cpi); ds.addSeries(spi);
        JFreeChart ch = ChartFactory.createTimeSeriesChart("Efficiency — CPI and SPI to date (1.00 = on plan)", null, null, ds, true, true, false);
        XYPlot plot = ch.getXYPlot();
        style(plot, new Color[]{ORANGE, BLUE});
        ValueMarker one = new ValueMarker(1.0);
        one.setPaint(Color.BLACK);
        plot.addRangeMarker(one);
        return new ChartPanel(ch);
    }

    private static void style(XYPlot plot, Color[] colors) {
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(new Color(225, 225, 225));
        plot.setDomainGridlinePaint(new Color(235, 235, 235));
        XYLineAndShapeRenderer r = (XYLineAndShapeRenderer) plot.getRenderer();
        for (int i = 0; i < colors.length; i++) {
            r.setSeriesPaint(i, colors[i]);
            r.setSeriesStroke(i, new BasicStroke(2f));
            r.setSeriesShapesVisible(i, false);
        }
        plot.getChart().getTitle().setFont(new Font("SansSerif", Font.BOLD, 13));
    }
}
