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

import java.awt.*;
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
        plot.addRangeMarker(bac);
        return ch;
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
        return ch;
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
