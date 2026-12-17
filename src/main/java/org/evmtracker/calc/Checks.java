package org.evmtracker.calc;

import org.evmtracker.model.ConditionReport;
import org.evmtracker.model.Line;
import org.evmtracker.model.Mod;
import org.evmtracker.model.Project;

import java.util.ArrayList;
import java.util.List;

import static org.evmtracker.calc.Xl.*;

/** The Checks sheet: what to look at before trusting the numbers. Results are keyed B6..B67 / C6..C67. */
public class Checks {
    public static final String LOOK = "LOOK", OK = "OK", INFO = "info";
    private static final int NL = Project.MAX_LINES, P = Project.PERIODS;

    public final Grid g = new Grid("Checks");
    public int lookCount;

    public Checks(Project p, Timeline t, Forecast f, Detail det) {
        Grid d = det.g;
        int asOf = t.asOf;
        // DATA IN HAND
        int reportedWeeks = 0;
        for (int k = 1; k <= P; k++) reportedWeeks += t.reported[k];
        put(6, reportedWeeks, INFO);
        flag(7, asOf != t.lastRep ? t.lastRep - asOf : 0);
        flag(8, d.num("B224"));
        int b9 = 0, b10 = 0, b12 = 0;
        double lastClose = d.n("B227");
        for (int k = 1; k <= P; k++) {
            if ((t.prelimWeek[k] == 1 || t.closeWeek[k] == 1) && t.reported[k] == 0) b9++;
            if (t.reported[k] == 1 && k <= asOf && t.pend[k] > lastClose) b10++;
            if (t.closeWeek[k] == 1 && t.costTyped[k] == 0 && k <= asOf) b12++;
        }
        flag(9, b9);
        put(10, b10, INFO);
        flag(11, t.lastRep - reportedWeeks);
        flag(12, b12);
        // ENTRIES
        int h = 0, c = 0, pr = 0;
        for (int i = 0; i < NL; i++)
            for (int k = 1; k <= P; k++) {
                if (t.hrs[i][k] < t.hrs[i][k - 1]) h++;
                if (t.cost[i][k] < t.cost[i][k - 1]) c++;
                if (t.prog[i][k] < t.prog[i][k - 1]) pr++;
            }
        flag(14, h); flag(15, c); flag(16, pr);
        int b17 = 0, b19 = 0, b20 = 0, b23 = 0, b24 = 0, b25 = 0, b26 = 0, b27 = 0, b28 = 0;
        int back = Math.max(1, asOf + 1 - (int) n(p.checkStaleWindow)) - 1;
        for (int i = 0; i < NL; i++) {
            Line l = p.lines.get(i);
            double hr = t.hrs[i][asOf], co = t.cost[i][asOf], pg = t.prog[i][asOf], ep = t.earnedPct[i][asOf];
            if (eqCi(l.earnedBy, "Units") && n(l.totalUnits) > 0 && pg > n(l.totalUnits)) b17++;
            if (eqCi(l.earnedBy, "Percent") && pg > 1) b17++;
            if ((t.budgetHours[i] > 0 && hr > 1.5 * t.budgetHours[i]) || (t.budget[i] > 0 && co > 1.5 * t.budget[i])) b19++;
            if (hr > 0 && co == 0) b20++;
            if (!blank(l.costType)) {
                boolean listed = false;
                for (String ty : p.costTypeName) if (eqCi(ty, l.costType)) listed = true;
                if (!listed) b23++;
            }
            boolean risk = eqCi(l.earnedBy, "Risk");
            if ((hr > 0 || co > 0) && t.budget[i] <= 0 && !risk) b24++;
            if (risk && (hr != 0 || co != 0 || pg != 0 || t.planTyped[i] != 0)) b25++;
            if (t.budget[i] > 0 && (hr > 0 || co > 0) && ep == 0) b26++;
            if (t.budget[i] > 0 && ep > 0 && co == 0) b27++;
            if (t.budget[i] > 0 && ((hr - t.hrs[i][back] > 0) || (co - t.cost[i][back] > 0))
                    && ep - t.earnedPct[i][back] == 0 && ep < 1) b28++;
        }
        flag(17, b17);
        int b18 = 0;
        for (int k = 1; k <= asOf; k++) if (t.bac > 0 && t.ac[k] - t.ac[k - 1] > n(p.checkCostJump) * t.bac) b18++;
        flag(18, b18); flag(19, b19); flag(20, b20);
        // LINES AND BASELINE
        int named = 0, ok = 0;
        for (int i = 0; i < NL; i++) { if (p.lines.get(i).isNamed()) named++; if ("OK".equals(t.rowCheck[i])) ok++; }
        flag(22, named - ok);
        flag(23, b23); flag(24, b24); flag(25, b25); flag(26, b26); flag(27, b27); flag(28, b28);
        int straight = 0, off = 0;
        for (int i = 0; i < NL; i++) {
            String pc = planCheck(p.lines.get(i), t, f, i);
            if (pc.startsWith("Straight")) straight++;
            if (pc.startsWith("Plan is")) off++;
        }
        put(29, straight, INFO);
        flag(30, off);
        flag(31, t.bac != 0 && t.bac0 == 0 ? 1 : 0);
        boolean growth = false;
        for (int i = 0; i < NL; i++) if (n(p.lines.get(i).growthBudget) != 0 || n(p.lines.get(i).growthHours) != 0) growth = true;
        int costMods = 0;
        for (Mod m : p.mods) if (startsWithCi(m.type, "Est cost") || eqCi(m.type, "LOE hours increase")) costMods++;
        flag(32, growth && costMods == 0 ? 1 : 0);
        // FORECAST AND RISK
        int left = 0, noRate = 0, typed = 0, riskNoAmt = 0;
        for (int i = 0; i < NL; i++) {
            if (Forecast.BUDGET_LEFT.equals(f.source[i])) left++;
            if ("Hours".equals(f.planIn[i]) && Forecast.WEEKLY_PLAN.equals(f.source[i]) && n(f.rate[i]) <= 0) noRate++;
            if (Forecast.TYPED_ETC.equals(f.source[i])) typed++;
            if ("Risk".equals(f.planIn[i]) && p.lines.get(i).typedEtc == null) riskNoAmt++;
        }
        flag(34, left); flag(35, noRate); put(36, typed, INFO);
        int early = 0;
        for (int k = 1; k <= asOf; k++) early += f.cellsTyped[k];
        put(37, early, INFO);
        put(38, f.pricedRisk, INFO);
        flag(39, riskNoAmt);
        double fin = d.n("B60");
        double b40 = fin == 0 ? 0 : fin - (p.isCp() ? d.num("B245") : d.num("B59"));
        put(40, b40, fin > 0 && Math.abs(b40) > 0.1 * fin ? LOOK : OK);
        flag(41, fin == 0 ? 0 : Math.max(0, d.num("B33") - fin));
        int lastOc = 0;
        for (int k = 1; k <= asOf; k++) if (p.openCommitments[k] != null) lastOc = k;
        put(42, lastOc == 0 ? 0 : asOf - lastOc, INFO);
        double b43 = 0;
        if (lastOc != 0 && lastOc < asOf)
            for (int i = 0; i < NL; i++) if (t.budgetHours[i] == 0) b43 += t.cost[i][asOf] - t.cost[i][lastOc];
        flag(43, b43);
        flag(44, d.isNum("B67") ? Math.max(0, d.num("B67")) : 0);
        flag(45, Math.max(0, Math.max(t.popEnd, f.finishInForce) - t.pend[P]));
        // MANAGEMENT RESERVE
        flag(47, p.reserveFactor == null ? 1 : 0);
        int b48 = 0;
        for (int y = 0; y < 7; y++) if ((d.num("D" + (81 + y)) != 0 || d.num("H" + (81 + y)) != 0) && p.escalation[y] == null) b48++;
        put(48, b48, INFO);
        put(49, d.num("B77"), INFO);
        // CONTRACT, FEE AND GROWTH
        flag(51, d.num("B16") > 0 ? Math.max(0, t.bac - d.num("B16")) : 0);
        put(52, d.num("B9"), INFO);
        int noDate = 0;
        for (Mod m : p.mods) if (m.amount != null && m.date == null) noDate++;
        flag(53, noDate);
        flag(54, p.isFfp() && !"Output".equals(p.ffpRevenueMethod) && fin == 0 && d.num("B33") > 0 ? 1 : 0);
        double b13 = d.n("B13"), b166 = d.n("B166");
        double b55 = p.isCp() && b13 > 0 && b166 > 0 ? Math.max(0, b166 - b13) : 0;
        double maxFee = 0;
        for (double fe : t.fee) maxFee = Math.max(maxFee, fe);
        String c55 = b55 > 0.01 * Math.max(1, b13) ? (b55 <= maxFee * Math.max(0, d.n("C432")) + 0.01 * Math.max(1, b13) ? INFO : LOOK) : OK;
        put(55, b55, c55);
        int b56 = p.isCp() && b166 == 0 ? 1 : 0;
        put(56, b56, b56 > 0 ? (p.isLoe() ? INFO : LOOK) : OK);
        double laborCost = 0;
        for (int i = 0; i < NL; i++) if (t.hrs[i][asOf] > 0 || t.budgetHours[i] > 0) laborCost += t.cost[i][asOf];
        flag(57, p.isTm() && t.billed[asOf] == 0 && laborCost > 0 ? 1 : 0);
        List<String> keys = new ArrayList<String>();
        for (org.evmtracker.model.Clin cl : p.clins) if (!blank(cl.clin)) keys.add(clinKey(cl.clin).toLowerCase());
        int b58 = 0, b59 = 0, b60 = 0;
        for (int i = 0; i < NL; i++) if (!t.clinKey[i].isEmpty() && !keys.contains(t.clinKey[i].toLowerCase())) b58++;
        for (Mod m : p.mods) if (!blank(m.clin) && !keys.contains(clinKey(m.clin).toLowerCase())) b59++;
        for (ConditionReport cr : p.crs) if (!blank(cr.clin) && !keys.contains(clinKey(cr.clin).toLowerCase())) b60++;
        flag(58, b58); flag(59, b59); put(60, b60, INFO);
        int b61 = 0, b62 = 0;
        for (ConditionReport cr : p.crs) {
            if (startsWithCi(cr.tag, "Cost impact") && cr.estimate == null) b61++;
            if (eqCi(cr.status, "Approved") && cr.approved == null) b62++;
            if (eqCi(cr.status, "Approved") && cr.approvedAmount == null) b62++;
        }
        flag(61, b61); flag(62, b62);
        double b63 = p.isCp() ? Math.max(0, -d.n("D239")) : 0;
        double tol = 0.001 * Math.max(1, d.n("B8"));
        put(63, b63, b63 <= tol ? OK : (b63 - d.n("D233") <= tol ? INFO : LOOK));
        int b64 = 0;
        if (p.isCp())
            for (Mod m : p.mods) {
                if (!eqCi(m.type, "Est cost / ceiling / price increase")) continue;
                boolean fee = false;
                for (Mod o : p.mods) if (eqCi(o.type, "Fee increase") && sameRef(o.ref, m.ref)) fee = true;
                if (!fee) b64++;
            }
        flag(64, b64);
        double b65;
        if (p.isCp()) b65 = n(p.fixedFee) == 0 && d.n("B432") != 0 ? 1 : 0;
        else {
            b65 = 0;
            for (Mod m : p.mods) if (eqCi(m.type, "Est cost increase (no fee)")) b65++;
            for (ConditionReport cr : p.crs) if (eqCi(cr.tag, "Cost impact (no fee)")) b65++;
        }
        put(65, b65, b65 > 0 ? (p.isCp() ? LOOK : INFO) : OK);
        put(66, p.isCp() ? d.n("B432") : 0, INFO);
        lookCount = 0;
        for (Object v : g.all().values()) if (LOOK.equals(v)) lookCount++;
        g.set("B67", lookCount);
    }

    /** COUNTIFS(ref, ref): two blank refs match each other as blank cells. */
    private static boolean sameRef(String a, String b) {
        if (blank(a)) return blank(b);
        return a.equalsIgnoreCase(str(b));
    }

    private void put(int row, double v, String c) { g.set("B" + row, v); g.set("C" + row, c); }
    private void flag(int row, double v) { put(row, v, v > 0 ? LOOK : OK); }

    /** Baseline F: the plan check text for one line. */
    public static String planCheck(Line l, Timeline t, Forecast f, int i) {
        if (!l.isNamed()) return "";
        if ("Risk".equals(f.planIn[i])) return "Risk — not planned";
        int typed = 0;
        for (int k = 1; k <= P; k++) if (l.baseline[k] != null) typed++;
        if (typed == 0) return "Straight line — no plan typed";
        double e = t.planTyped[i], b = "Hours".equals(f.planIn[i]) ? t.budgetHours[i] : t.budget[i];
        if (Math.abs(e - b) <= 0.005 * Math.max(1, b)) return "Plan = budget";
        return e > b ? String.format("Plan is %,.0f over budget", e - b) : String.format("Plan is %,.0f under budget", b - e);
    }
}
