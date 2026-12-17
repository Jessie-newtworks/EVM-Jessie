package org.evmtracker.calc;

import org.evmtracker.model.Line;
import org.evmtracker.model.Project;

import static org.evmtracker.calc.Xl.*;

/**
 * The Timeline sheet and the calculated rows of Setup: the calendar, the data date, every
 * to-date series by line and the project totals by period. Arrays are indexed by period
 * (0 = the start column, 1..265 = periods); line arrays by line (0..39) then period.
 */
public class Timeline {
    public static final int P = Project.PERIODS;
    public static final int NL = Project.MAX_LINES;
    private static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December"};

    final Project p;

    // Setup calculated block (rows 66-81)
    public double popStart, popEnd, firstEnd, stepDays, notifyThreshold, lookAheadDays;
    public int lastRep, asOf, fyStartMonth;
    public double dataDate;

    public final double[] pend = new double[P + 1];
    public final int[] reported = new int[P + 1];

    // Lines derived columns
    public final double[] budgetHours = new double[NL];   // Lines N
    public final double[] budget = new double[NL];        // Lines O
    public final double[] fee = new double[NL];           // Lines Q
    public final String[] shownAs = new String[NL];       // Lines V
    public final String[] rowCheck = new String[NL];      // Lines T
    public final String[] clinKey = new String[NL];       // Lines U

    // Blocks 1-5
    public final double[][] hrs = new double[NL][P + 1];
    public final double[][] cost = new double[NL][P + 1];
    public final double[][] prog = new double[NL][P + 1];
    public final double[][] earnedPct = new double[NL][P + 1];
    public final double[][] plannedPct = new double[NL][P + 1];
    public final double[] planTyped = new double[NL];      // Timeline F177
    public final double[] lineStart = new double[NL];
    public final double[] lineFinish = new double[NL];

    // Block 6 totals
    public final double[] actHrs = new double[P + 1], plannedHrs = new double[P + 1], earnedHrs = new double[P + 1];
    public final double[] pv = new double[P + 1], ev = new double[P + 1], ac = new double[P + 1];
    public final double[] cpi = new double[P + 1], spi = new double[P + 1], hrsCpi = new double[P + 1], hrsSpi = new double[P + 1];
    public final double[] eacCpi = new double[P + 1];
    public final double[] financeEac = new double[P + 1], openCommit = new double[P + 1], billed = new double[P + 1], pmFinish = new double[P + 1];
    public final String[] topRisk = new String[P + 1], milestone = new String[P + 1], commentary = new String[P + 1];
    public final double[] milestoneDate = new double[P + 1];
    public final int[] hoursTyped = new int[P + 1], costTyped = new int[P + 1], progTyped = new int[P + 1];
    public final int[] closeWeek = new int[P + 1], prelimWeek = new int[P + 1];

    // Named totals on Lines row 46
    public double bac, bac0, bacG, budgetHrsTotal, budgetHrs0, budgetHrsG;
    public int nWork, nRisk;

    public Timeline(Project p) {
        this.p = p;
        compute();
    }

    public Line line(int i) { return p.lines.get(i); }
    /** INDEX(row, AsOf+1): the value at the data date. */
    public static double at(double[] row, int period) { return row[period]; }

    private void compute() {
        popStart = n(p.popStart);
        popEnd = n(p.popEnd);
        stepDays = "Biweekly".equals(p.frequency) ? 14 : 7;
        // B69 first period end
        if ("Monthly".equals(p.frequency)) firstEnd = eomonth(popStart, 0);
        else if (p.firstEndOverride != null) firstEnd = p.firstEndOverride;
        else {
            int idx = 6;
            for (int i = 0; i < DAYS.length; i++) if (DAYS[i].equalsIgnoreCase(str(p.weekEndingDay))) idx = i + 1;
            firstEnd = popStart + mod(idx - weekday(popStart), 7);
        }
        fyStartMonth = 1;
        for (int i = 0; i < MONTHS.length; i++) if (MONTHS[i].equalsIgnoreCase(str(p.fiscalYearStartMonth))) fyStartMonth = i + 1;
        notifyThreshold = p.notifyThreshold == null ? (p.isTm() ? 0.85 : 0.75) : p.notifyThreshold;
        lookAheadDays = p.lookAheadDays == null ? (p.isTm() ? 30 : 60) : p.lookAheadDays;

        pend[0] = popStart;
        pend[1] = firstEnd;
        for (int k = 2; k <= P; k++)
            pend[k] = "Monthly".equals(p.frequency) ? eomonth(pend[k - 1], 1) : pend[k - 1] + stepDays;

        computeLines();

        boolean hWeek = "This week".equals(p.hoursBasis), cWeek = "This week".equals(p.costBasis), uWeek = "This week".equals(p.unitsBasis);
        for (int k = 1; k <= P; k++) {
            for (int i = 0; i < NL; i++) {
                Line l = line(i);
                if (l.hours[k] != null) hoursTyped[k]++;
                if (l.cost[k] != null) costTyped[k]++;
                if (l.progress[k] != null) progTyped[k]++;
            }
            reported[k] = hoursTyped[k] + costTyped[k] + progTyped[k] > 0 ? 1 : 0;
            closeWeek[k] = "Y".equalsIgnoreCase(p.closeWeek[k]) ? 1 : 0;
            prelimWeek[k] = "Y".equalsIgnoreCase(p.preliminary[k]) ? 1 : 0;
        }
        lastRep = 0;
        for (int k = 1; k <= P; k++) if (reported[k] == 1) lastRep = k;
        asOf = p.viewAsOfPeriod == null ? lastRep : (int) Math.max(0, Math.min(P, Math.floor(p.viewAsOfPeriod)));
        dataDate = pend[asOf];

        for (int i = 0; i < NL; i++) {
            Line l = line(i);
            boolean units = eqCi(l.earnedBy, "Units");
            for (int k = 1; k <= P; k++) {
                hrs[i][k] = l.hours[k] == null ? hrs[i][k - 1] : (hWeek ? hrs[i][k - 1] + l.hours[k] : l.hours[k]);
                cost[i][k] = l.cost[k] == null ? cost[i][k - 1] : (cWeek ? cost[i][k - 1] + l.cost[k] : l.cost[k]);
                prog[i][k] = l.progress[k] == null ? prog[i][k - 1] : (units && uWeek ? prog[i][k - 1] + l.progress[k] : l.progress[k]);
            }
            // Block 5: planned %
            boolean named = l.isNamed();
            boolean risk = eqCi(l.earnedBy, "Risk");
            lineStart[i] = l.baselineStart == null ? popStart : l.baselineStart;
            lineFinish[i] = l.baselineFinish == null ? popEnd : l.baselineFinish;
            double typed = 0;
            for (int k = 1; k <= P; k++) typed += n(l.baseline[k]);
            planTyped[i] = typed;
            double cum = 0;
            for (int k = 1; k <= P; k++) {
                cum += n(l.baseline[k]);
                double v;
                if (!named || risk) v = 0;
                else if (typed > 0) v = cum / typed;
                else if (pend[k] >= lineFinish[i]) v = 1;
                else if (pend[k] <= lineStart[i]) v = 0;
                else v = (pend[k] - lineStart[i]) / (lineFinish[i] - lineStart[i]);
                plannedPct[i][k] = v;
            }
            // Block 4: earned %
            double units0 = n(l.totalUnits);
            for (int k = 1; k <= P; k++) {
                double v;
                if (risk) v = 0;
                else if (eqCi(l.earnedBy, "Level of effort")) v = plannedPct[i][k];
                else if (units) v = units0 > 0 ? Math.min(1, prog[i][k] / units0) : 0;
                else v = Math.min(1, prog[i][k]);
                earnedPct[i][k] = v;
            }
        }

        for (int k = 1; k <= P; k++) {
            double ah = 0, ph = 0, eh = 0, pvk = 0, evk = 0, ack = 0;
            for (int i = 0; i < NL; i++) {
                ah += hrs[i][k];
                ph += budgetHours[i] * plannedPct[i][k];
                eh += budgetHours[i] * earnedPct[i][k];
                pvk += budget[i] * plannedPct[i][k];
                evk += budget[i] * earnedPct[i][k];
                ack += cost[i][k];
            }
            actHrs[k] = ah; plannedHrs[k] = ph; earnedHrs[k] = eh; pv[k] = pvk; ev[k] = evk; ac[k] = ack;
            cpi[k] = ack > 0 ? evk / ack : 0;
            spi[k] = pvk > 0 ? evk / pvk : 0;
            hrsCpi[k] = ah > 0 ? eh / ah : 0;
            hrsSpi[k] = ph > 0 ? eh / ph : 0;
            eacCpi[k] = cpi[k] > 0 ? bac / cpi[k] : 0;
            financeEac[k] = p.financeEac[k] != null ? p.financeEac[k] : financeEac[k - 1];
            openCommit[k] = p.openCommitments[k] != null ? p.openCommitments[k] : openCommit[k - 1];
            billed[k] = p.billedLabor[k] != null ? p.billedLabor[k] : billed[k - 1];
            pmFinish[k] = p.forecastFinish[k] != null ? p.forecastFinish[k] : pmFinish[k - 1];
            topRisk[k] = !blank(p.topRisk[k]) ? p.topRisk[k] : str(topRisk[k - 1]);
            milestone[k] = !blank(p.nextMilestone[k]) ? p.nextMilestone[k] : str(milestone[k - 1]);
            milestoneDate[k] = p.nextMilestoneDate[k] != null ? p.nextMilestoneDate[k] : milestoneDate[k - 1];
            commentary[k] = !blank(p.commentary[k]) ? p.commentary[k] : str(commentary[k - 1]);
        }
        topRisk[0] = ""; milestone[0] = ""; commentary[0] = "";
    }

    /** Lines sheet calculated columns N, O, Q, T, U, V and the row-46 totals. */
    private void computeLines() {
        String[] typeList = p.costTypeName;
        for (int i = 0; i < NL; i++) {
            Line l = line(i);
            boolean risk = eqCi(l.earnedBy, "Risk");
            budgetHours[i] = risk ? 0 : n(l.initialHours) + n(l.growthHours);
            budget[i] = risk ? 0 : n(l.initialBudget) + n(l.growthBudget);
            if (!l.isNamed() || risk || p.isFfp()) fee[i] = 0;
            else if (l.feeOverride != null) fee[i] = l.feeOverride;
            else {
                double f = 0;
                for (int t = 0; t < typeList.length; t++)
                    if (!blank(typeList[t]) && eqCi(typeList[t], l.costType)) { f = n(p.costTypeFee[t]); break; }
                fee[i] = f;
            }
            clinKey[i] = clinKey(l.clin);
            rowCheck[i] = rowCheck(l, i);
            if (!risk) {
                bac0 += n(l.initialBudget); bacG += n(l.growthBudget);
                budgetHrs0 += n(l.initialHours); budgetHrsG += n(l.growthHours);
            }
            bac += budget[i];
            budgetHrsTotal += budgetHours[i];
            if (l.isNamed()) { if (risk) nRisk++; else nWork++; }
        }
        for (int i = 0; i < NL; i++) shownAs[i] = shownAs(i);
    }

    private String rowCheck(Line l, int i) {
        if (!l.isNamed()) {
            boolean any = !blank(l.description) || !blank(l.clin) || !blank(l.costType) || !blank(l.earnedBy)
                    || l.totalUnits != null || l.baselineStart != null || l.baselineFinish != null || l.initialHours != null
                    || l.initialBudget != null || l.growthHours != null || l.growthBudget != null || l.feeOverride != null || !blank(l.notes);
            return any ? "Name the line in column B" : "";
        }
        if (blank(l.earnedBy)) return "Pick how it earns";
        if (eqCi(l.earnedBy, "Risk")) {
            if (l.totalUnits != null || l.initialHours != null || l.initialBudget != null || l.growthHours != null || l.growthBudget != null)
                return "Risk line: clear units and budgets";
            return blank(l.notes) ? "Risk line: write its basis in Notes" : "OK";
        }
        if (blank(l.costType)) return "Pick a cost type";
        if (eqCi(l.earnedBy, "Units") && n(l.totalUnits) <= 0) return "Enter total units";
        if (budget[i] <= 0) return "No budget — earns nothing";
        if (l.baselineStart != null && l.baselineFinish != null && l.baselineFinish < l.baselineStart) return "Finish is before start";
        return "OK";
    }

    /** Lines V: the name used on every other sheet, disambiguating a code typed on several rows. */
    private String shownAs(int i) {
        Line l = line(i);
        if (!l.isNamed()) return "";
        int same = 0;
        for (int j = 0; j < NL; j++) if (eqCi(line(j).code, l.code)) same++;
        if (same <= 1) return l.code;
        boolean risk = eqCi(l.earnedBy, "Risk");
        StringBuilder sb = new StringBuilder(l.code);
        if (risk) sb.append(" · Risk");
        else if (!blank(l.costType)) sb.append(" · ").append(l.costType);
        if (!blank(l.clin)) sb.append(" · ").append(clinText(l.clin));
        int dup = 0, before = 0;
        for (int j = 0; j < NL; j++) {
            Line o = line(j);
            boolean m = eqCi(o.code, l.code) && sameCell(o.clin, l.clin) && eqCiBlank(o.costType, l.costType)
                    && eqCi(o.earnedBy, "Risk") == risk;
            if (m) { dup++; if (j <= i) before++; }
        }
        if (dup > 1) sb.append(" (").append(before).append(")");
        return sb.toString();
    }
    private static boolean eqCiBlank(String a, String b) { return str(a).equalsIgnoreCase(str(b)); }
    private static boolean sameCell(Object a, Object b) {
        if (blank(a) && blank(b)) return true;
        if (a instanceof Number && b instanceof Number) return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        if (a == null || b == null) return false;
        return a.toString().equalsIgnoreCase(b.toString());
    }
}
