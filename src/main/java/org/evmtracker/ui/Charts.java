package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Timeline;
import org.evmtracker.model.Project;

import java.awt.Color;
import java.text.DecimalFormat;
import java.text.FieldPosition;
import java.text.NumberFormat;
import java.text.ParsePosition;

/** The Dashboard charts, shared by the Dashboard, present mode and the PowerPoint export. */
public final class Charts {
    private Charts() {}
    private static final Color GRAY = new Color(120, 120, 120), BLUE = new Color(31, 92, 168), ORANGE = new Color(214, 110, 20);

    public static LineChart ev(Engine e) {
        Timeline t = e.timeline;
        LineChart ch = new LineChart("Earned value — cost before the reserve ($)");
        LineChart.Series pv = ch.series("PV (plan)", GRAY, false), ev = ch.series("EV (earned)", BLUE, false),
                ac = ch.series("AC (actual)", ORANGE, false), fc = ch.series("Forecast cost (AC + to go)", new Color(240, 160, 90), true);
        double end = Math.max(t.popEnd, e.forecast.finishInForce);
        for (int k = 1; k <= Project.PERIODS; k++) {
            if (t.pend[k] > end + 7 || t.pend[k] <= 0) break;
            pv.add(t.pend[k], t.pv[k]);
            if (k <= t.asOf) { ev.add(t.pend[k], t.ev[k]); ac.add(t.pend[k], t.ac[k]); }
        }
        if (t.asOf > 0) {
            double run = t.ac[t.asOf];
            fc.add(t.pend[t.asOf], run);
            for (int k = t.asOf + 1; k <= Project.PERIODS; k++) {
                if (e.forecast.cost[k] == 0 && k > e.forecast.spreadEnd) break;
                run += e.forecast.cost[k];
                fc.add(t.pend[k], run);
            }
        }
        ch.levels.add(new LineChart.Level(t.bac, "BAC " + Fmt.money(t.bac), Color.DARK_GRAY));
        ch.axisFormat = new CompactMoney();
        ch.tipFormat = new DecimalFormat("$#,##0");
        ch.money = true;
        if (t.asOf > 0 && t.dataDate > 0) ch.dateLines.add(new LineChart.DateLine(t.dataDate, "Data date " + Fmt.date(t.dataDate), BLUE, true));
        if (t.popEnd > 0) ch.dateLines.add(new LineChart.DateLine(t.popEnd, "PoP end " + Fmt.date(t.popEnd), Color.DARK_GRAY, false));
        return ch;
    }

    public static LineChart index(Engine e) {
        Timeline t = e.timeline;
        LineChart ch = new LineChart("Efficiency — CPI and SPI to date (1.00 = on plan)");
        LineChart.Series cpi = ch.series("CPI", ORANGE, false), spi = ch.series("SPI", BLUE, false);
        for (int k = 1; k <= t.asOf; k++) {
            if (t.ac[k] > 0) cpi.add(t.pend[k], t.cpi[k]);
            if (t.pv[k] > 0) spi.add(t.pend[k], t.spi[k]);
        }
        ch.levels.add(new LineChart.Level(1.0, null, Color.BLACK));
        // Below 0.92 / 0.90 is red on the thresholds: shade the band under the amber line so a dip stands out.
        ch.shadeBelow = 0.95;
        double[] r = indexRange(cpi, spi);
        if (r != null) {
            ch.range = r;
            if (r[2] > 0) ch.note = "Early weeks outside " + Fmt.idx(r[0]) + "–" + Fmt.idx(r[1]) + " run off the scale";
        }
        ch.axisFormat = ch.tipFormat = new DecimalFormat("0.00");
        return ch;
    }

    /**
     * The CPI/SPI scale: fitted to the trend after the first few reported weeks, which swing wildly while little is
     * spent or planned, and always showing 0.80–1.20 around the 1.00 line. Returns {low, high, clipped (1 or 0)}.
     */
    static double[] indexRange(LineChart.Series... series) {
        double lo = 0.8, hi = 1.2, allLo = lo, allHi = hi;
        boolean any = false;
        for (LineChart.Series ts : series) {
            Double[] vs = ts.points.values().toArray(new Double[0]);
            int n = vs.length, skip = n > 8 ? 4 : 0;
            for (int i = 0; i < n; i++) {
                double d = vs[i];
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
}
