package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Timeline;
import org.evmtracker.calc.Xl;
import org.evmtracker.model.Project;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardXYToolTipGenerator;
import org.jfree.chart.plot.IntervalMarker;
import org.jfree.chart.title.TextTitle;
import org.jfree.chart.ui.Layer;
import org.jfree.chart.ui.RectangleAnchor;
import org.jfree.chart.ui.TextAnchor;
import org.evmtracker.present.G2Canvas;

import java.awt.*;
import java.text.DecimalFormat;
import java.text.FieldPosition;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.LocalDate;

/** The Dashboard charts, shared by the Dashboard, present mode and the PowerPoint export. */
public final class Charts {
    private Charts() {}
    private static final Color GRAY = new Color(120, 120, 120), BLUE = new Color(31, 92, 168), ORANGE = new Color(214, 110, 20);

    private static Day day(double serial) {
        LocalDate d = Xl.toDate(serial);
        return new Day(d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    public static JFreeChart ev(Engine e) {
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
        bac.setLabelBackgroundColor(new Color(255, 255, 255, 200));
        bac.setLabelFont(new Font(G2Canvas.FONT, Font.PLAIN, 10));
        plot.addRangeMarker(bac);
        NumberAxis y = (NumberAxis) plot.getRangeAxis();
        y.setNumberFormatOverride(new CompactMoney());
        ((XYLineAndShapeRenderer) plot.getRenderer()).setDefaultToolTipGenerator(
                new StandardXYToolTipGenerator("{0}  ·  {1}  ·  {2}", new SimpleDateFormat("M/d/yyyy"), new DecimalFormat("$#,##0")));
        if (t.asOf > 0 && t.dataDate > 0) plot.addDomainMarker(dateLine(t.dataDate, "Data date " + Fmt.date(t.dataDate), BLUE, true));
        if (t.popEnd > 0) plot.addDomainMarker(dateLine(t.popEnd, "PoP end " + Fmt.date(t.popEnd), Color.DARK_GRAY, false));
        return ch;
    }

    /** A dashed vertical line at a date, labeled on its left. */
    private static ValueMarker dateLine(double serial, String label, Color color, boolean atTop) {
        ValueMarker m = new ValueMarker(day(serial).getMiddleMillisecond());
        m.setPaint(color);
        m.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
        m.setLabel(label);
        m.setLabelFont(new Font(G2Canvas.FONT, Font.PLAIN, 10));
        m.setLabelPaint(color);
        m.setLabelBackgroundColor(new Color(255, 255, 255, 200));
        // label just left of the line: at the top, or at the bottom so it clears the lines near the end of the work
        m.setLabelAnchor(atTop ? RectangleAnchor.TOP_LEFT : RectangleAnchor.BOTTOM_LEFT);
        m.setLabelTextAnchor(atTop ? TextAnchor.TOP_RIGHT : TextAnchor.BOTTOM_RIGHT);
        return m;
    }

    public static JFreeChart index(Engine e) {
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
        // Below 0.92 / 0.90 is red on the thresholds: shade the band under the amber line so a dip stands out.
        IntervalMarker low = new IntervalMarker(0, 0.95);
        low.setPaint(new Color(198, 40, 40, 18));
        plot.addRangeMarker(low, Layer.BACKGROUND);
        double[] r = indexRange(cpi, spi);
        if (r != null) {
            plot.getRangeAxis().setRange(r[0], r[1]);
            if (r[2] > 0) {
                TextTitle note = new TextTitle("Early weeks outside " + Fmt.idx(r[0]) + "–" + Fmt.idx(r[1]) + " run off the scale", new Font(G2Canvas.FONT, Font.ITALIC, 10));
                note.setPaint(GRAY);
                ch.addSubtitle(note);
            }
        }
        ((XYLineAndShapeRenderer) plot.getRenderer()).setDefaultToolTipGenerator(
                new StandardXYToolTipGenerator("{0}  ·  {1}  ·  {2}", new SimpleDateFormat("M/d/yyyy"), new DecimalFormat("0.00")));
        return ch;
    }

    /**
     * The CPI/SPI scale: fitted to the trend after the first few reported weeks, which swing wildly while little is
     * spent or planned, and always showing 0.80–1.20 around the 1.00 line. Returns {low, high, clipped (1 or 0)}.
     */
    static double[] indexRange(TimeSeries... series) {
        double lo = 0.8, hi = 1.2, allLo = lo, allHi = hi;
        boolean any = false;
        for (TimeSeries ts : series) {
            int n = ts.getItemCount(), skip = n > 8 ? 4 : 0;
            for (int i = 0; i < n; i++) {
                Number v = ts.getValue(i);
                if (v == null || Double.isNaN(v.doubleValue()) || Double.isInfinite(v.doubleValue())) continue;
                double d = v.doubleValue();
                allLo = Math.min(allLo, d); allHi = Math.max(allHi, d);
                if (i < skip) continue;
                lo = Math.min(lo, d); hi = Math.max(hi, d);
                any = true;
            }
        }
        if (!any) return null;
        lo = Math.max(0, Math.floor((lo - 0.05) * 10) / 10);
        hi = Math.ceil((hi + 0.05) * 10) / 10;
        return new double[]{lo, hi, allLo < lo || allHi > hi ? 1 : 0};
    }

    /** Dollars in short form for chart axes: $950, $12K, $1.2M. */
    static final class CompactMoney extends NumberFormat {
        @Override public StringBuffer format(double v, StringBuffer to, FieldPosition pos) {
            double a = Math.abs(v);
            String sign = v < 0 ? "-" : "";
            if (a >= 1e9) return to.append(sign).append('$').append(trim(a / 1e9)).append('B');
            if (a >= 1e6) return to.append(sign).append('$').append(trim(a / 1e6)).append('M');
            if (a >= 1e3) return to.append(sign).append('$').append(trim(a / 1e3)).append('K');
            return to.append(sign).append('$').append(new DecimalFormat("#,##0").format(a));
        }
        private static String trim(double x) { return new DecimalFormat(x >= 100 ? "#,##0" : "#,##0.#").format(x); }
        @Override public StringBuffer format(long v, StringBuffer to, FieldPosition pos) { return format((double) v, to, pos); }
        @Override public Number parse(String s, ParsePosition pos) { return null; }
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
        // the same typeface as the slides (Calibri or Segoe UI on Windows), so screen, slides and export match
        String face = G2Canvas.FONT;
        plot.getChart().getTitle().setFont(new Font(face, Font.BOLD, 13));
        plot.getChart().getTitle().setPaint(new Color(40, 40, 40));
        if (plot.getChart().getLegend() != null) {
            plot.getChart().getLegend().setItemFont(new Font(face, Font.PLAIN, 11));
            plot.getChart().getLegend().setFrame(org.jfree.chart.block.BlockBorder.NONE);
        }
        plot.getRangeAxis().setTickLabelFont(new Font(face, Font.PLAIN, 11));
        plot.getDomainAxis().setTickLabelFont(new Font(face, Font.PLAIN, 11));
        plot.setOutlineVisible(false);
        plot.setDomainGridlinesVisible(false);

    }
}
