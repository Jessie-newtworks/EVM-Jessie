package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Grid;
import org.evmtracker.calc.Xl;
import org.evmtracker.model.Project;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The management thresholds of the Contract Performance Tracking procedure, Enclosure (4), as the
 * procedure issues them (amber is explained in the review; red needs a corrective action and a decision).
 * The workbook does not flag these; the app does.
 */
public final class Thresholds {
    private Thresholds() {}
    public enum Level { GREEN, AMBER, RED, NA }

    public static class Result {
        public final String measure, value, rule;
        public final Level level;
        Result(String m, String v, String r, Level l) { measure = m; value = v; rule = r; level = l; }
    }

    public static final String CURRENT_TEMPLATE = "7.2";

    public static List<Result> evaluate(Engine e, LocalDate today) {
        Grid d = e.detail.g;
        Project p = e.project;
        List<Result> out = new ArrayList<Result>();
        boolean costType = !p.isFfp();
        double ac = d.num("B33"), pv = d.num("B31");
        out.add(below("CPI", ac > 0, d.num("B39"), 0.97, 0.92, Fmt.idx(d.num("B39")), "amber below 0.97 · red below 0.92"));
        out.add(below("SPI", pv > 0, d.num("B40"), 0.95, 0.90, Fmt.idx(d.num("B40")), "amber below 0.95 · red below 0.90"));
        double base = d.n("B262");
        double vacPct = base == 0 ? 0 : d.n("C263") / base;
        out.add(below("VAC with the reserve, % of budget", base != 0, vacPct, -0.03, -0.08, Fmt.pct(vacPct), "amber below −3% · red below −8%"));
        out.add(above("TCPI", d.isNum("B62"), d.n("B62"), 1.05, 1.15, d.isNum("B62") ? Fmt.idx(d.n("B62")) : "n/a", "amber above 1.05 · red above 1.15"));
        if (costType) {
            Level l = !d.isNum("B194") ? Level.NA : ("NOTIFY".equals(d.get("B195")) || d.n("B194") >= 0.75) ? Level.RED : d.n("B194") >= 0.70 ? Level.AMBER : Level.GREEN;
            out.add(new Result("Incurred + look-ahead, % of basis", d.isNum("B194") ? Fmt.pct(d.n("B194")) + " · " + d.text("B195") : "n/a",
                    "amber at 70% · red at 75% or NOTIFY", l));
            if (d.isNum("B196")) {
                double days = d.n("B196") - e.timeline.dataDate;
                out.add(new Result("Days to the projected threshold date", Fmt.general(days) + " (" + Fmt.date(d.n("B196")) + ")",
                        "amber at 90 · red at 60", days <= 60 ? Level.RED : days <= 90 ? Level.AMBER : Level.GREEN));
            } else out.add(new Result("Days to the projected threshold date", d.text("B196"), "amber at 90 · red at 60", Level.NA));
        }
        if (p.isCp()) {
            String t = d.text("B198");
            out.add(new Result("Estimated-cost test", t, "red on OVERRUN or UNDERRUN", "OK".equals(t) ? Level.GREEN : Level.RED));
        }
        out.add(above("Growth pending, % of contract cost basis", d.isNum("B212"), d.n("B212"), 0.03, 0.07,
                d.isNum("B212") ? Fmt.pct(d.n("B212")) : "n/a", "amber at 3% · red at 7%", true));
        if (p.isFfp() || p.isTm())
            out.add(below("Margin to date", d.isNum("B176"), d.n("B176"), 0.08, 0.04, d.isNum("B176") ? Fmt.pct(d.n("B176")) : "n/a", "amber below 8% · red below 4%"));
        if (p.isLof()) {
            double f = d.n("B199");
            out.add(new Result("Funds required to complete", Fmt.money(f), "amber above $0 · red above $100,000",
                    f > 100000 ? Level.RED : f > 0 ? Level.AMBER : Level.GREEN));
        }
        int look = e.checks.lookCount;
        out.add(new Result("Checks to look at", String.valueOf(look), "amber at 1 or more (red if unexplained at review)", look > 0 ? Level.AMBER : Level.GREEN));
        if (e.timeline.lastRep > 0) {
            long age = today.toEpochDay() - Xl.toDate(e.timeline.dataDate).toEpochDay();
            out.add(new Result("Data date older than (days)", age + " (" + Fmt.date(e.timeline.dataDate) + ")", "amber over 14 · red over 30",
                    age > 30 ? Level.RED : age > 14 ? Level.AMBER : Level.GREEN));
        }
        String v = p.templateVersion == null ? "?" : p.templateVersion;
        out.add(new Result("Template version", v, "amber if not the current release (" + CURRENT_TEMPLATE + ")",
                v.startsWith(CURRENT_TEMPLATE) ? Level.GREEN : Level.AMBER));
        return out;
    }

    private static Result below(String m, boolean applies, double v, double amber, double red, String shown, String rule) {
        if (!applies) return new Result(m, "n/a", rule, Level.NA);
        return new Result(m, shown, rule, v < red ? Level.RED : v < amber ? Level.AMBER : Level.GREEN);
    }
    private static Result above(String m, boolean applies, double v, double amber, double red, String shown, String rule) {
        return above(m, applies, v, amber, red, shown, rule, false);
    }
    private static Result above(String m, boolean applies, double v, double amber, double red, String shown, String rule, boolean inclusive) {
        if (!applies) return new Result(m, "n/a", rule, Level.NA);
        boolean r = inclusive ? v >= red : v > red, a = inclusive ? v >= amber : v > amber;
        return new Result(m, shown, rule, r ? Level.RED : a ? Level.AMBER : Level.GREEN);
    }
}
