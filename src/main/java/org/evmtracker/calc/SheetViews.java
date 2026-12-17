package org.evmtracker.calc;

import org.apache.poi.ss.util.CellReference;
import org.evmtracker.model.Project;

import static org.evmtracker.calc.Xl.*;

/**
 * The calculated cells of Lines, Baseline, Forecast and Timeline as {@link Grid}s keyed by their workbook
 * address. Used to trace a figure back to its sheet and by the tests that compare the engine with Excel.
 */
public final class SheetViews {
    private SheetViews() {}
    private static final int P = Project.PERIODS, NL = Project.MAX_LINES;

    static String col(int period) { return CellReference.convertNumToColString(8 + period); } // period 0 = I, 1 = J

    public static Grid lines(Engine e) {
        Timeline t = e.timeline;
        Grid g = new Grid("Lines");
        for (int i = 0; i < NL; i++) {
            int r = 6 + i;
            g.set("N" + r, t.budgetHours[i]); g.set("O" + r, t.budget[i]); g.set("Q" + r, t.fee[i]);
            g.set("S" + r, t.budgetHours[i] > 0 && t.budget[i] > 0 ? (Object) (t.budget[i] / t.budgetHours[i]) : "");
            g.set("T" + r, t.rowCheck[i]); g.set("U" + r, t.clinKey[i]); g.set("V" + r, t.shownAs[i]);
        }
        g.set("J46", t.budgetHrs0); g.set("K46", t.bac0); g.set("L46", t.budgetHrsG); g.set("M46", t.bacG);
        g.set("N46", t.budgetHrsTotal); g.set("O46", t.bac);
        return g;
    }

    public static Grid baseline(Engine e) {
        Grid g = new Grid("Baseline");
        for (int i = 0; i < NL; i++)
            g.set("F" + (8 + i), Checks.planCheck(e.project.lines.get(i), e.timeline, e.forecast, i));
        return g;
    }

    public static Grid forecast(Engine e) {
        Forecast f = e.forecast;
        Grid g = new Grid("Forecast");
        g.set("C4", f.finishInForce); g.set("C5", f.spreadEnd); g.set("C6", f.untypedEtc); g.set("D6", f.untypedHrs);
        for (int i = 0; i < NL; i++) {
            int r = 8 + i;
            g.set("C" + r, f.planIn[i]);
            g.set("D" + r, f.rate[i] == null ? (Object) "" : f.rate[i]);
            g.set("G" + r, f.estimate[i] == null ? (Object) "" : f.estimate[i]);
            g.set("H" + r, f.toGoHrs[i] == null ? (Object) "" : f.toGoHrs[i]);
            g.set("I" + r, f.source[i]);
        }
        g.set("G48", f.uncommitted); g.set("H48", f.toGoHours); g.set("G49", f.openCommit); g.set("G50", f.pricedRisk);
        for (int k = 1; k <= P; k++) {
            String c = col(k);
            g.set(c + "53", f.typedHrs[k]); g.set(c + "54", f.typedCost[k]); g.set(c + "55", f.spread[k]);
            g.set(c + "56", f.cost[k]); g.set(c + "57", f.hours[k]); g.set(c + "58", f.cellsTyped[k]);
        }
        return g;
    }

    public static Grid timeline(Engine e) {
        Timeline t = e.timeline;
        Grid g = new Grid("Timeline");
        int a = t.asOf;
        for (int k = 0; k <= P; k++) {
            String c = col(k);
            g.set(c + "5", t.pend[k]);
            if (k == 0) continue;
            g.set(c + "6", t.reported[k]);
            for (int i = 0; i < NL; i++) {
                g.set(c + (9 + i), t.hrs[i][k]); g.set(c + (51 + i), t.cost[i][k]); g.set(c + (93 + i), t.prog[i][k]);
                g.set(c + (135 + i), t.earnedPct[i][k]); g.set(c + (177 + i), t.plannedPct[i][k]);
            }
            double[][] rows = {t.actHrs, null, t.plannedHrs, t.earnedHrs, t.pv, t.ev, t.ac, null, null, null, null, null,
                    t.cpi, t.spi, t.hrsCpi, t.hrsSpi, t.eacCpi, t.financeEac, t.openCommit, t.billed, t.pmFinish};
            for (int j = 0; j < rows.length; j++) if (rows[j] != null) g.set(c + (219 + j), rows[j][k]);
            g.set(c + "220", t.actHrs[k] - t.actHrs[k - 1]);
            g.set(c + "226", t.pv[k] - t.pv[k - 1]); g.set(c + "227", t.ev[k] - t.ev[k - 1]); g.set(c + "228", t.ac[k] - t.ac[k - 1]);
            g.set(c + "229", t.ev[k] - t.ac[k]); g.set(c + "230", t.ev[k] - t.pv[k]);
            g.set(c + "240", t.topRisk[k]); g.set(c + "241", t.milestone[k]); g.set(c + "242", t.milestoneDate[k]); g.set(c + "243", t.commentary[k]);
            g.set(c + "244", t.hoursTyped[k]); g.set(c + "245", t.costTyped[k]); g.set(c + "246", t.progTyped[k]);
            g.set(c + "247", t.closeWeek[k]); g.set(c + "248", t.prelimWeek[k]);
        }
        for (int i = 0; i < NL; i++) {
            g.set("H" + (9 + i), t.hrs[i][a]); g.set("H" + (51 + i), t.cost[i][a]); g.set("H" + (93 + i), t.prog[i][a]);
            g.set("H" + (135 + i), t.earnedPct[i][a]); g.set("H" + (177 + i), t.plannedPct[i][a]);
            g.set("D" + (177 + i), e.project.lines.get(i).isNamed() ? (Object) t.lineStart[i] : "");
            g.set("F" + (177 + i), t.planTyped[i]);
        }
        return g;
    }

    /** Setup's calculated block (rows 58-81). */
    public static Grid setup(Engine e) {
        Timeline t = e.timeline;
        Grid g = new Grid("Setup");
        g.set("B66", t.lastRep); g.set("B67", t.asOf); g.set("B68", t.dataDate); g.set("B69", t.firstEnd);
        g.set("B70", t.stepDays); g.set("B71", t.notifyThreshold); g.set("B72", t.lookAheadDays);
        g.set("B79", t.nWork); g.set("B80", t.nRisk); g.set("B81", t.fyStartMonth);
        for (int y = 0; y < 7; y++) g.set("C" + (58 + y), e.detail.yearStart[y]);
        return g;
    }

    /** Excel stores TRUE/FALSE; the Setup flags B73:B77 are booleans. */
    static Object bool(boolean b) { return b; }
}
