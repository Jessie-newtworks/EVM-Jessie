package org.evmtracker.calc;

import org.evmtracker.model.Line;
import org.evmtracker.model.Project;

import static org.evmtracker.calc.Xl.*;

/** The Forecast sheet: the estimate for uncommitted work by line and the forecast curve by period. */
public class Forecast {
    public static final String WEEKLY_PLAN = "Weekly plan", TYPED_ETC = "Typed ETC", BUDGET_LEFT = "Budget left", RISK = "Risk";
    private static final int P = Project.PERIODS, NL = Project.MAX_LINES;

    public final String[] planIn = new String[NL];   // C: Hours / Dollars / Risk / ""
    public final Double[] rate = new Double[NL];     // D: $/hr used (Hours lines only)
    public final Double[] estimate = new Double[NL]; // G: estimate used ($); null = blank row
    public final Double[] toGoHrs = new Double[NL];  // H
    public final String[] source = new String[NL];   // I

    public double finishInForce;   // C4 (FinDate)
    public int spreadEnd;          // C5 (SpreadEnd)
    public double untypedEtc, untypedHrs; // C6, D6
    public double uncommitted, toGoHours; // G48, H48
    public double openCommit;      // G49
    public double pricedRisk;      // G50
    public final double[] typedHrs = new double[P + 1];     // row 53
    public final double[] typedCost = new double[P + 1];    // row 54
    public final double[] spread = new double[P + 1];       // row 55
    public final double[] cost = new double[P + 1];         // row 56
    public final double[] hours = new double[P + 1];        // row 57
    public final int[] cellsTyped = new int[P + 1];         // row 58

    public Forecast(Project p, Timeline t) {
        int asOf = t.asOf;
        for (int i = 0; i < NL; i++) {
            Line l = p.lines.get(i);
            if (!l.isNamed()) { planIn[i] = ""; source[i] = ""; continue; }
            boolean risk = eqCi(l.earnedBy, "Risk");
            planIn[i] = risk ? "Risk" : (t.budgetHours[i] > 0 ? "Hours" : "Dollars");
            if ("Hours".equals(planIn[i])) {
                double h = t.hrs[i][asOf], c = t.cost[i][asOf];
                if (l.rateOverride != null) rate[i] = l.rateOverride;
                else if (h > 0 && c > 0) rate[i] = c / h;
                else if (t.budget[i] > 0) rate[i] = t.budget[i] / t.budgetHours[i];
                else rate[i] = p.defaultRate == null ? 0.0 : p.defaultRate;
            }
            boolean typedAhead = false;
            double sumAhead = 0;
            for (int k = asOf + 1; k <= P; k++) if (l.toGo[k] != null) { typedAhead = true; sumAhead += l.toGo[k]; }
            if (risk) source[i] = RISK;
            else if (typedAhead) source[i] = WEEKLY_PLAN;
            else if (l.typedEtc != null) source[i] = TYPED_ETC;
            else source[i] = BUDGET_LEFT;

            if (risk) estimate[i] = 0.0;
            else if (WEEKLY_PLAN.equals(source[i])) estimate[i] = sumAhead * ("Hours".equals(planIn[i]) ? n(rate[i]) : 1);
            else if (TYPED_ETC.equals(source[i])) estimate[i] = l.typedEtc;
            else estimate[i] = Math.max(0, t.budget[i] * (1 - t.earnedPct[i][asOf]));

            if ("Hours".equals(planIn[i])) {
                if (WEEKLY_PLAN.equals(source[i])) toGoHrs[i] = sumAhead;
                else toGoHrs[i] = n(rate[i]) > 0 ? estimate[i] / rate[i] : 0;
            }
        }
        double pmFinish = t.pmFinish[asOf];
        double maxFinish = 0;
        for (int i = 0; i < NL; i++) maxFinish = Math.max(maxFinish, n(p.lines.get(i).baselineFinish));
        finishInForce = pmFinish > 0 ? pmFinish : Math.max(maxFinish, t.popEnd);
        int before = 0;
        for (int k = 1; k <= P; k++) if (t.pend[k] < finishInForce) before++;
        spreadEnd = Math.min(P, Math.max(asOf + 1, before + 1));

        for (int i = 0; i < NL; i++) {
            if (estimate[i] != null) uncommitted += estimate[i];
            if (toGoHrs[i] != null) toGoHours += toGoHrs[i];
            if (!WEEKLY_PLAN.equals(source[i])) {
                if (estimate[i] != null) untypedEtc += estimate[i];
                if (toGoHrs[i] != null) untypedHrs += toGoHrs[i];
            }
            if (RISK.equals(planIn[i])) pricedRisk += n(p.lines.get(i).typedEtc);
        }
        openCommit = t.openCommit[asOf];

        double span = Math.max(1, spreadEnd - asOf);
        for (int k = 1; k <= P; k++) {
            double h = 0, c = 0;
            int typed = 0;
            for (int i = 0; i < NL; i++) {
                Double v = p.lines.get(i).toGo[k];
                if (v != null) typed++;
                if (k <= asOf || v == null) continue;
                if ("Hours".equals(planIn[i])) { h += v; c += v * n(rate[i]); }
                else if ("Dollars".equals(planIn[i])) c += v;
            }
            cellsTyped[k] = typed;
            typedHrs[k] = k <= asOf ? 0 : h;
            typedCost[k] = k <= asOf ? 0 : c;
            boolean inSpread = k > asOf && k <= spreadEnd;
            spread[k] = inSpread ? (untypedEtc + openCommit) / span : 0;
            cost[k] = typedCost[k] + spread[k];
            hours[k] = typedHrs[k] + (inSpread ? untypedHrs / span : 0);
        }
    }
}
