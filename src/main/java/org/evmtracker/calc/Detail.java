package org.evmtracker.calc;

import org.evmtracker.model.Clin;
import org.evmtracker.model.ConditionReport;
import org.evmtracker.model.Line;
import org.evmtracker.model.Mod;
import org.evmtracker.model.Project;

import java.util.ArrayList;
import java.util.List;

import static org.evmtracker.calc.Xl.*;

/**
 * The Detail sheet: every figure behind the Dashboard, read at the data date. Values are kept in a
 * {@link Grid} under the Detail cell address they reproduce, so "d.num("B55")" is the EAC exactly
 * as Detail!B55 works it out.
 */
public class Detail {
    static final String NA = "n/a";
    private static final int NL = Project.MAX_LINES, P = Project.PERIODS;
    public static final int LINE_ROW = 92, RES_LINE_ROW = 278, CODE_ROW = 322, CLIN_TYPE_ROW = 366, CLIN_ROW = 151, TYPE_ROW = 137;

    public final Grid g = new Grid("Detail");
    final Project p;
    final Timeline t;
    final Forecast f;
    final boolean ffp, cp, loe, tm, lof;
    final int asOf;
    final double dd;

    public Detail(Project p, Timeline t, Forecast f) {
        this.p = p; this.t = t; this.f = f;
        ffp = p.isFfp(); cp = p.isCp(); loe = p.isLoe(); tm = p.isTm(); lof = p.isLof();
        asOf = t.asOf; dd = t.dataDate;
        compute();
    }

    // ---------- Mods and CR_Log helpers (SUMIF / SUMIFS over the tables) ----------
    private interface ModFilter { boolean ok(Mod m); }
    private double sumMods(ModFilter fl, boolean inForce) {
        double s = 0;
        for (Mod m : p.mods) {
            if (!fl.ok(m)) continue;
            if (inForce && (m.date == null || m.date > dd)) continue;
            s += n(m.amount);
        }
        return s;
    }
    private static final ModFilter EST_COST = new ModFilter() { public boolean ok(Mod m) { return startsWithCi(m.type, "Est cost"); } };
    private static ModFilter type(final String ty) { return new ModFilter() { public boolean ok(Mod m) { return eqCi(m.type, ty); } }; }
    private static ModFilter typeClin(final ModFilter base, final String key) {
        return new ModFilter() { public boolean ok(Mod m) { return base.ok(m) && clinKey(m.clin).equalsIgnoreCase(key); } };
    }
    private static boolean onOrBefore(Double d, double limit) { return d != null && d <= limit; }

    private double setupFeeTypedOrLines() {
        double s = 0;
        for (int i = 0; i < NL; i++) s += t.fee[i] * n(p.lines.get(i).initialBudget) * (t.line(i).isRisk() ? 1 : 1);
        return s;
    }

    private void compute() {
        Grid d = g;
        // ---- fee basics needed early ----
        double feeLines = 0, feeLines0 = 0;
        for (int i = 0; i < NL; i++) {
            Line l = p.lines.get(i);
            feeLines += t.fee[i] * t.budget[i];
            feeLines0 += t.fee[i] * n(l.initialBudget);   // L_Budget0 = Lines K
        }
        d.set("B166", cp ? (Object) feeLines : NA);
        double feeIncAll = sumMods(type("Fee increase"), false);
        double feeTyped = n(p.fixedFee);
        d.set("B170", cp ? (Object) (feeTyped + feeIncAll > 0 ? feeTyped + feeIncAll : feeLines) : NA);
        d.set("B171", loe ? (Object) (n(p.loeHours) + sumMods(type("LOE hours increase"), false)) : NA);

        // ---- CONTRACT POSITION ----
        double estAll = sumMods(EST_COST, false), estInForce = sumMods(EST_COST, true);
        double initial = ffp ? n(p.ffpPrice) : tm ? n(p.ceiling) : cp ? n(p.estCost) + (feeTyped > 0 ? feeTyped : feeLines0) : 0;
        d.set("B6", initial);
        double current = ffp ? n(p.ffpPrice) + estAll : tm ? n(p.ceiling) + estAll : cp ? n(p.estCost) + estAll + d.num("B170") : 0;
        d.set("B8", current);
        d.set("B7", current - initial);
        d.set("B11", ffp ? (Object) (n(p.ffpPrice) + estInForce) : NA);
        d.set("B12", cp ? (Object) (n(p.estCost) + estInForce) : NA);
        d.set("B13", cp ? (Object) (feeTyped + sumMods(type("Fee increase"), true)) : NA);
        d.set("B14", tm ? (Object) (n(p.ceiling) + estInForce) : NA);
        d.set("B15", loe ? (Object) (n(p.loeHours) + sumMods(type("LOE hours increase"), true)) : NA);
        d.set("B16", ffp ? d.num("B11") : tm ? d.num("B14") : cp ? d.num("B12") : 0.0);
        d.set("B17", estInForce);
        d.set("B18", sumMods(type("Funding allotment"), true));
        d.set("B167", cp ? (Object) (d.n("B13") > 0 ? d.num("B13") : feeLines) : NA);
        d.set("B10", ffp ? d.num("B11") : tm ? d.num("B14") : cp ? d.num("B12") + d.num("B167") : 0.0);
        d.set("B9", d.num("B8") - d.num("B10"));
        d.set("B19", t.bac0);
        d.set("B20", t.bacG);
        d.set("B21", t.bac);
        d.set("B22", t.bac - d.num("B16"));
        d.set("B23", t.budgetHrs0);
        d.set("B24", t.budgetHrsG);
        d.set("B25", t.budgetHrsTotal);
        d.set("B26", p.baselineApproved == null ? (Object) "not recorded" : p.baselineApproved);

        // CPFF cost funded without fee (rows 431-436), needed by the fee rules
        d.set("B431", cp ? (Object) Math.max(0, d.num("B8") - d.n("B170")) : NA); // = B264
        d.set("C431", cp ? d.get("B12") : NA);
        d.set("B432", cp ? (Object) sumMods(type("Est cost increase (no fee)"), false) : NA);
        d.set("C432", cp ? (Object) sumMods(type("Est cost increase (no fee)"), true) : NA);
        d.set("B433", cp ? (Object) (d.num("B431") - d.num("B432")) : NA);
        d.set("C433", cp ? (Object) (d.num("C431") - d.num("C432")) : NA);
        d.set("B434", cp ? (Object) d.n("B170") : NA);
        d.set("C434", cp ? (Object) d.n("B167") : NA);
        d.set("B435", cp ? (Object) (d.n("B433") <= 0 ? 0 : d.num("B434") / d.num("B433")) : NA);
        d.set("C435", cp ? (Object) (d.n("C433") <= 0 ? 0 : d.num("C434") / d.num("C433")) : NA);
        d.set("B436", cp ? (Object) (d.n("B431") <= 0 ? 0 : d.num("B434") / d.num("B431")) : NA);
        d.set("C436", cp ? (Object) (d.n("C431") <= 0 ? 0 : d.num("C434") / d.num("C431")) : NA);

        // ---- PERFORMANCE ----
        double pv = t.pv[asOf], ev = t.ev[asOf], ac = t.ac[asOf], bac = t.bac;
        d.set("B30", dd);
        d.set("B31", pv); d.set("B32", ev); d.set("B33", ac);
        d.set("B34", bac == 0 ? 0 : pv / bac); d.set("B35", bac == 0 ? 0 : ev / bac); d.set("B36", bac == 0 ? 0 : ac / bac);
        d.set("B37", ev - ac); d.set("B38", ev - pv);
        d.set("B39", t.cpi[asOf]); d.set("B40", t.spi[asOf]);
        d.set("B41", t.actHrs[asOf]); d.set("B42", t.plannedHrs[asOf]); d.set("B43", t.earnedHrs[asOf]);
        d.set("B44", t.hrsCpi[asOf]); d.set("B45", t.hrsSpi[asOf]);
        d.set("B46", t.actHrs[asOf] - (asOf > 0 ? t.actHrs[asOf - 1] : 0));
        d.set("B47", t.ac[asOf] - (asOf > 0 ? t.ac[asOf - 1] : 0));
        d.set("B48", t.ev[asOf] - (asOf > 0 ? t.ev[asOf - 1] : 0));

        // ---- OUTLOOK (part 1) ----
        d.set("B52", f.openCommit);
        d.set("B53", f.uncommitted);
        d.set("B54", f.openCommit + f.uncommitted);
        d.set("B57", t.eacCpi[asOf]);
        d.set("B58", f.pricedRisk);
        d.set("B60", t.financeEac[asOf]);
        d.set("B62", bac - ac <= 0 ? (Object) NA : (bac - ev) / (bac - ac));
        d.set("B63", f.toGoHours);
        d.set("B64", t.actHrs[asOf] + f.toGoHours);
        d.set("B65", f.finishInForce);
        d.set("B66", t.popEnd);
        d.set("B67", (f.finishInForce == 0 || t.popEnd == 0) ? (Object) NA : f.finishInForce - t.popEnd);
        d.set("B76", ac + f.openCommit + f.uncommitted);

        // ---- fee earned and at completion ----
        double b15 = d.n("B15"), c433 = d.n("C433");
        if (cp) {
            double accrued;
            if (feeLines > 0) { accrued = 0; for (int i = 0; i < NL; i++) accrued += t.fee[i] * t.cost[i][asOf]; }
            else if (loe) accrued = b15 == 0 ? 0 : d.num("B167") * t.actHrs[asOf] / b15;
            else accrued = c433 > 0 ? d.num("B167") * ac / c433 : 0;
            d.set("B168", accrued);
            d.set("B169", Math.min(d.num("B167"), accrued));
            d.set("B172", loe ? d.num("B170") * Math.min(1, d.n("B171") == 0 ? 0 : d.num("B64") / d.num("B171")) : d.num("B170"));
        } else { d.set("B168", NA); d.set("B169", NA); d.set("B172", NA); }

        lineTable();
        reserve();

        // ---- OUTLOOK (part 2) ----
        double reserveTotal = d.num("B77");
        d.set("B55", ac + d.num("B54") + reserveTotal);
        d.set("B56", bac - d.num("B55"));
        d.set("B59", d.num("B55") + d.num("B58"));

        revenueFeeProfitPrelim();
        cpffSection();
        withWithoutReserve();
        d.set("B61", d.n("B60") == 0 ? (Object) NA : d.num("B60") - (cp ? d.num("B245") : d.num("B59")));
        revenueFeeProfitPost();
        funding();
        growth();
        narrativeAndData();
        byCostType();
        byClin();
        byChargeCode();
        byClinAndType();
        percentages();
        noFee();
    }

    // ---------------- BY LINE (rows 92-133) ----------------
    final double[] lineFeePct = new double[NL], lineFee = new double[NL];
    final int[] resClass = new int[NL];
    private void lineTable() {
        Grid d = g;
        double sC = 0, sD = 0, sE = 0, sG = 0, sH = 0, sI = 0, sK = 0, sL = 0, sM = 0, sO = 0, sP = 0, sQ = 0, sR = 0, sS = 0, sU = 0;
        for (int i = 0; i < NL; i++) {
            int r = LINE_ROW + i;
            Line l = p.lines.get(i);
            String name = t.shownAs[i];
            d.set("A" + r, name);
            boolean risk = eqCi(l.earnedBy, "Risk");
            // fee % (T) and fee / handling $ (U)
            double tPct;
            if (risk) tPct = 0;
            else if (cp) tPct = d.n("B166") > 0 ? t.fee[i] : (!loe && d.n("B12") > 0 ? d.n("B167") / d.num("B12") : 0);
            else if (tm) tPct = (t.budgetHours[i] > 0 || t.hrs[i][asOf] > 0) ? 0 : t.fee[i];
            else tPct = 0;
            double hAct = t.cost[i][asOf];
            double uFee = (loe && d.n("B166") == 0) ? (d.n("B15") == 0 ? 0 : d.n("B167") * t.hrs[i][asOf] / d.num("B15")) : tPct * hAct;
            lineFeePct[i] = tPct; lineFee[i] = uFee;
            if (name.isEmpty()) {
                for (char c = 'B'; c <= 'U'; c++) d.set(c + "" + r, "");
                continue;
            }
            double ep = t.earnedPct[i][asOf];
            double evL = t.budget[i] * ep;
            double est = f.estimate[i] == null ? 0 : f.estimate[i];
            d.set("B" + r, risk ? "Risk line" : str(l.costType));
            d.set("C" + r, risk ? 0 : n(l.initialBudget));
            d.set("D" + r, risk ? 0 : n(l.growthBudget));
            d.set("E" + r, t.budget[i]);
            d.set("F" + r, ep);
            d.set("G" + r, evL);
            d.set("H" + r, hAct);
            d.set("I" + r, evL - hAct);
            d.set("J" + r, hAct <= 0 ? (Object) "" : evL / hAct);
            d.set("K" + r, t.budgetHours[i]);
            d.set("L" + r, t.hrs[i][asOf]);
            d.set("M" + r, t.budgetHours[i] * ep);
            d.set("N" + r, f.source[i]);
            d.set("O" + r, est);
            d.set("P" + r, hAct + est);
            d.set("Q" + r, t.budget[i] - (hAct + est));
            d.set("R" + r, n(f.toGoHrs[i]));
            d.set("S" + r, "Risk".equals(f.planIn[i]) ? n(l.typedEtc) : 0.0);
            d.set("T" + r, tPct);
            d.set("U" + r, uFee);
            sC += d.num("C" + r); sD += d.num("D" + r); sE += t.budget[i]; sG += evL; sH += hAct; sI += evL - hAct;
            sK += t.budgetHours[i]; sL += t.hrs[i][asOf]; sM += t.budgetHours[i] * ep; sO += est; sP += hAct + est;
            sQ += t.budget[i] - hAct - est; sR += n(f.toGoHrs[i]); sS += d.num("S" + r); sU += uFee;
        }
        // row 132 (O, P, Q) is completed after the reserve is known; row 133 totals likewise
        lineSums = new double[]{sC, sD, sE, sG, sH, sI, sK, sL, sM, sO, sP, sQ, sR, sS, sU};
    }
    private double[] lineSums;

    private void finishLineTotals() {
        Grid d = g;
        double oc = d.num("B52"), mr = d.n("B77");
        d.set("O132", oc); d.set("P132", oc + mr); d.set("Q132", -(oc + mr));
        double[] s = lineSums;
        d.set("C133", s[0]); d.set("D133", s[1]); d.set("E133", s[2]);
        d.set("F133", s[2] == 0 ? 0 : s[3] / s[2]);
        d.set("G133", s[3]); d.set("H133", s[4]); d.set("I133", s[5]);
        d.set("J133", s[4] <= 0 ? (Object) "" : s[3] / s[4]);
        d.set("K133", s[6]); d.set("L133", s[7]); d.set("M133", s[8]);
        d.set("O133", s[9] + oc); d.set("P133", s[10] + oc + mr); d.set("Q133", s[11] - oc - mr);
        d.set("R133", s[12]); d.set("S133", s[13]); d.set("U133", s[14]);
    }

    // ---------------- MANAGEMENT RESERVE (rows 69-88, 276-318) ----------------
    final double[] yearStart = new double[7], yearEnd = new double[7];
    final int[] yearIdx = new int[7];
    final double[] yearShare = new double[7];
    final double[][] resPosted = new double[NL][7], resToGo = new double[NL][7];
    private void reserve() {
        Grid d = g;
        boolean factorSet = p.reserveFactor != null;
        double factor = factorSet ? p.reserveFactor : 0;
        d.set("B71", factorSet ? (Object) p.reserveFactor : "not set");
        d.set("C71", "Yes");
        d.set("D71", eqCi(p.reserveOnOdc, "N") ? "No" : "Yes");
        d.set("E71", eqCi(p.reserveOnCommitments, "N") ? "No" : "Yes");
        d.set("F71", cp ? (eqCi(p.reserveOnFee, "N") ? "No" : "Yes") : NA);
        boolean odc = "Yes".equals(d.get("D71")), com = "Yes".equals(d.get("E71")), feeOn = "Yes".equals(d.get("F71"));

        // Setup C58:C64 year starts; Detail B/C 81-87
        double y1 = t.popStart == 0 ? 0 : date(year(t.firstEnd) - (month(t.firstEnd) < t.fyStartMonth ? 1 : 0), t.fyStartMonth, 1);
        for (int y = 0; y < 7; y++) yearStart[y] = y1 == 0 ? 0 : date(year(y1) + y, t.fyStartMonth, 1);
        for (int y = 0; y < 6; y++) yearEnd[y] = yearStart[y] == 0 ? 0 : yearStart[y + 1] - 1;
        double[] esc = new double[7];
        for (int y = 0; y < 7; y++) esc[y] = p.escalation[y] == null ? 1 : p.escalation[y];

        // L: periods to go in each year, M: share, N: period index at the year end
        int[] weeks = new int[7];
        int total = 0;
        for (int k = 1; k <= P; k++) {
            if (k <= asOf || k > f.spreadEnd) continue;
            int y = yearOf(t.pend[k]);
            if (y >= 0) { weeks[y]++; total++; }
        }
        for (int y = 0; y < 7; y++) {
            if (total == 0) yearShare[y] = yearOf(dd) == y ? 1 : 0;
            else yearShare[y] = weeks[y] / (double) total;
            if (y < 6) {
                int c = 0;
                for (int k = 1; k <= P; k++) if (t.pend[k] <= yearEnd[y]) c++;
                yearIdx[y] = Math.min(asOf, c);
            } else yearIdx[y] = asOf;
        }

        // by line (rows 278-317)
        double[] o = new double[7], pp = new double[7], r = new double[7], s = new double[7];
        double[] col = new double[21];
        for (int i = 0; i < NL; i++) {
            Line l = p.lines.get(i);
            int row = RES_LINE_ROW + i;
            int cls = (t.budgetHours[i] > 0 || t.hrs[i][asOf] > 0) ? 1 : (l.isNamed() && !eqCi(l.earnedBy, "Risk") && odc ? 2 : 0);
            resClass[i] = cls;
            d.set("B" + row, cls);
            double postedSum = 0, accr = 0, togoSum = 0, est = 0;
            for (int y = 0; y < 7; y++) {
                double v = cls > 0 ? t.cost[i][yearIdx[y]] - (y == 0 ? 0 : t.cost[i][yearIdx[y - 1]]) : 0;
                resPosted[i][y] = v;
                d.set(String.valueOf((char) ('C' + y)) + row, v);
                postedSum += v; accr += v * esc[y];
                double tg = 0;
                if (cls > 0) {
                    if (Forecast.WEEKLY_PLAN.equals(f.source[i])) {
                        double mult = "Hours".equals(f.planIn[i]) ? n(f.rate[i]) : 1;
                        double sum = 0;
                        for (int k = asOf + 1; k <= P; k++) if (l.toGo[k] != null && yearOf(t.pend[k]) == y) sum += l.toGo[k];
                        tg = mult * sum;
                    } else tg = n(f.estimate[i]) * yearShare[y];
                }
                resToGo[i][y] = tg;
                d.set(String.valueOf((char) ('L' + y)) + row, tg);
                togoSum += tg; est += tg * esc[y];
                if (cls == 1) { o[y] += v; r[y] += tg; } else if (cls == 2) { pp[y] += v; s[y] += tg; }
            }
            d.set("J" + row, postedSum); d.set("K" + row, factor * accr);
            d.set("S" + row, togoSum); d.set("T" + row, factor * est); d.set("U" + row, factor * accr + factor * est);
            col[0] += postedSum; col[1] += factor * accr; col[2] += togoSum; col[3] += factor * est; col[4] += factor * (accr + est);
        }
        d.set("J318", col[0]); d.set("K318", col[1]); d.set("S318", col[2]); d.set("T318", col[3]); d.set("U318", col[4]);

        // fee recognized by the end of each year (W81:W87)
        double[] w = new double[7];
        for (int y = 0; y < 7; y++) w[y] = feeAt(yearIdx[y]);
        double oc = d.num("B52");
        double feeToGo = cp ? Math.max(0, d.n("B172") - d.n("B169")) : 0;
        double sumD = 0, sumF = 0, sumG = 0, sumH = 0, sumI = 0, sumJ = 0, sumK = 0;
        double c72 = 0, d72 = 0, f72 = 0, c74 = 0, d74 = 0, e74 = 0, f74 = 0;
        for (int y = 0; y < 7; y++) {
            int row = 81 + y;
            double q = feeOn ? (y == 0 ? w[0] : w[y] - w[y - 1]) : 0;
            double tt = com ? oc * yearShare[y] : 0;
            double u = feeOn ? feeToGo * yearShare[y] : 0;
            double dd_ = o[y] + pp[y] + q, h = r[y] + s[y] + tt + u;
            d.set("B" + row, yearStart[y]);
            d.set("C" + row, y < 6 ? (Object) yearEnd[y] : "and later");
            d.set("D" + row, dd_); d.set("E" + row, esc[y]); d.set("F" + row, dd_ * esc[y]); d.set("G" + row, dd_ * esc[y] * factor);
            d.set("H" + row, h); d.set("I" + row, h * esc[y]); d.set("J" + row, h * esc[y] * factor);
            d.set("K" + row, dd_ * esc[y] * factor + h * esc[y] * factor);
            d.set("L" + row, weeks[y]); d.set("M" + row, yearShare[y]); d.set("N" + row, yearIdx[y]);
            d.set("O" + row, o[y]); d.set("P" + row, pp[y]); d.set("Q" + row, q);
            d.set("R" + row, r[y]); d.set("S" + row, s[y]); d.set("T" + row, tt); d.set("U" + row, u); d.set("W" + row, w[y]);
            sumD += dd_; sumF += dd_ * esc[y]; sumG += dd_ * esc[y] * factor; sumH += h; sumI += h * esc[y]; sumJ += h * esc[y] * factor;
            sumK += dd_ * esc[y] * factor + h * esc[y] * factor;
            c72 += o[y] * esc[y]; d72 += pp[y] * esc[y]; f72 += q * esc[y];
            c74 += r[y] * esc[y]; d74 += s[y] * esc[y]; e74 += tt * esc[y]; f74 += u * esc[y];
        }
        d.set("D88", sumD); d.set("E88", sumD == 0 ? (Object) "" : sumF / sumD); d.set("F88", sumF); d.set("G88", sumG);
        d.set("H88", sumH); d.set("I88", sumI); d.set("J88", sumJ); d.set("K88", sumK); d.set("L88", total);
        double mSum = 0; for (double v : yearShare) mSum += v;
        d.set("M88", mSum);
        d.set("B72", sumF); d.set("C72", c72); d.set("D72", d72); d.set("E72", 0.0); d.set("F72", f72);
        d.set("B73", sumG); d.set("C73", c72 * factor); d.set("D73", d72 * factor); d.set("E73", 0.0); d.set("F73", f72 * factor);
        d.set("B74", sumI); d.set("C74", c74); d.set("D74", d74); d.set("E74", e74); d.set("F74", f74);
        d.set("B75", sumJ); d.set("C75", c74 * factor); d.set("D75", d74 * factor); d.set("E75", e74 * factor); d.set("F75", f74 * factor);
        d.set("B76", t.ac[asOf] + d.num("B54"));
        d.set("B77", sumG + sumJ);
        d.set("C77", (c72 + c74) * factor); d.set("D77", (d72 + d74) * factor); d.set("E77", e74 * factor); d.set("F77", (f72 + f74) * factor);
        finishLineTotals();
    }

    /** Which reserve year (0..6) a date falls in; -1 before year 1 when year 1 has a start. */
    int yearOf(double date) {
        if (date <= yearEnd[0]) return 0;
        for (int y = 1; y < 6; y++) if (date > yearEnd[y - 1] && date <= yearEnd[y]) return y;
        if (date > yearEnd[5]) return 6;
        return -1;
    }

    /** Detail W81: the fee recognized at a period (capped at the fixed fee used). */
    private double feeAt(int period) {
        if (!cp) return 0;
        Grid d = g;
        double v;
        if (d.n("B166") > 0) { v = 0; for (int i = 0; i < NL; i++) v += t.fee[i] * t.cost[i][period]; }
        else if (loe) v = d.n("B15") == 0 ? 0 : d.n("B167") * t.actHrs[period] / d.num("B15");
        else v = d.n("C433") > 0 ? d.n("B167") * t.ac[period] / d.num("C433") : 0;
        return Math.min(d.n("B167"), v);
    }

    // ---------------- REVENUE, FEE AND PROFIT (162-180) ----------------
    private void revenueFeeProfitPrelim() {
        Grid d = g;
        double ac = d.num("B33"), bac = t.bac;
        d.set("B173", tm ? (Object) t.billed[asOf] : NA);
        if (tm) {
            double s = 0;
            for (int i = 0; i < NL; i++) if (t.budgetHours[i] == 0 && t.hrs[i][asOf] == 0) s += (1 + t.fee[i]) * t.cost[i][asOf];
            d.set("B174", s);
        } else d.set("B174", NA);
        double rev;
        if (ffp) {
            double ratio = "Output".equals(p.ffpRevenueMethod) ? (bac == 0 ? 0 : d.num("B32") / bac) : (d.n("B60") == 0 ? 0 : ac / d.num("B60"));
            rev = ratio * d.num("B11");
        } else if (tm) rev = Math.min(d.num("B14"), d.num("B173") + d.num("B174"));
        else if (cp) rev = ac + d.num("B169");
        else rev = 0;
        d.set("B164", rev);
        d.set("B175", rev - ac);
        d.set("B176", rev == 0 ? (Object) NA : (rev - ac) / rev);
        d.set("B180", loe ? (Object) (d.n("B15") == 0 ? 0 : d.num("B41") / d.num("B15")) : NA);
        String rule;
        if (ffp) rule = NA;
        else if (tm) rule = "T&M: handling % on non-labor cost; no fee line";
        else if (d.n("B166") > 0) rule = (loe ? "CPFF-LOE" : "CPFF-Completion") + ": the fee line earns fee % × actual cost by line, capped at the fixed fee";
        else rule = loe ? "CPFF-LOE: no fee % on the Lines, so the fee earns by hours delivered ÷ level of effort"
                : "CPFF-Completion: no fee % on the Lines, so the fixed fee is spread over all cost";
        d.set("B165", rule);
    }
    private void revenueFeeProfitPost() {
        Grid d = g;
        d.set("B177", ffp ? (Object) (d.num("B8") - d.num("B55")) : cp ? d.get("C266") : NA);
        d.set("B178", ffp ? (Object) (d.num("B8") - d.num("B59")) : NA);
        d.set("B179", ffp && d.n("B60") > 0 ? (Object) (d.num("B8") - d.num("B60")) : NA);
    }

    // ---------------- CPFF: cost + reserve + fee (230-247) ----------------
    private void cpffSection() {
        Grid d = g;
        if (!cp) {
            for (String a : new String[]{"B232", "C232", "D232", "B233", "C233", "D233", "B234", "C234", "D234", "B235", "C235", "D235",
                    "B236", "C236", "D236", "B237", "C237", "D237", "B238", "C238", "D238", "B239", "C239", "D239", "B240", "C240", "D240",
                    "B243", "B244", "B245", "B246", "B247"}) d.set(a, NA);
            return;
        }
        double bac = t.bac;
        d.set("B232", bac); d.set("C232", d.num("B33")); d.set("D232", d.num("B76"));
        d.set("B233", 0.0); d.set("C233", d.num("B73")); d.set("D233", d.num("B77"));
        d.set("B236", d.num("B170")); d.set("C236", d.num("B169")); d.set("D236", d.num("B172"));
        double b166 = d.n("B166"), b170 = d.num("B170"), b433 = d.n("B433");
        double b234 = b166 > 0 ? b166 : loe ? (d.n("B171") == 0 ? 0 : b170 * t.budgetHrsTotal / d.num("B171")) : (b433 > 0 ? b170 * bac / b433 : 0);
        d.set("B234", Math.min(d.num("B236"), b234));
        d.set("C234", d.num("B169"));
        double d234;
        if (b166 > 0) {
            d234 = 0;
            for (int i = 0; i < NL; i++) d234 += t.fee[i] * t.cost[i][asOf] + t.fee[i] * n(f.estimate[i]);
        } else if (loe) d234 = d.n("B171") == 0 ? 0 : b170 * d.num("B64") / d.num("B171");
        else d234 = b433 > 0 ? b170 * d.num("B76") / b433 : 0;
        d.set("D234", Math.min(d.num("D236"), d234));
        d.set("B235", d.num("B236") - d.num("B234")); d.set("C235", "at completion"); d.set("D235", d.num("D236") - d.num("D234"));
        for (String c : new String[]{"B", "C", "D"}) d.set(c + "237", d.num(c + "232") + d.num(c + "233") + d.num(c + "236"));
        d.set("B238", d.num("B8")); d.set("C238", d.num("B10")); d.set("D238", d.num("B8"));
        for (String c : new String[]{"B", "C", "D"}) {
            d.set(c + "239", d.num(c + "238") - d.num(c + "237"));
            d.set(c + "240", d.num(c + "232") == 0 ? 0 : d.num(c + "236") / d.num(c + "232"));
        }
        d.set("B243", d.get("B435"));
        d.set("B244", d.num("B237") - d.num("D237"));
        d.set("B245", d.num("D237") + f.pricedRisk);
        double fee0 = 0;
        for (int i = 0; i < NL; i++) fee0 += t.fee[i] * n(p.lines.get(i).initialBudget);
        d.set("B246", t.bac0 + (n(p.fixedFee) > 0 ? n(p.fixedFee) : fee0));
        d.set("B247", d.num("B237") - d.num("B246"));
    }

    // ---------------- WITH AND WITHOUT THE RESERVE (249-273) ----------------
    private void withWithoutReserve() {
        Grid d = g;
        double[] b = new double[30], c = new double[30];
        set2(251, d.num("B53"), d.num("B53"));
        set2(252, d.num("B52"), d.num("B52"));
        set2(253, 0, d.num("B75"));
        set2(254, d.num("B251") + d.num("B252") + d.num("B253"), d.num("C251") + d.num("C252") + d.num("C253"));
        set2(255, d.num("B33"), d.num("B33"));
        set2(256, 0, d.num("B73"));
        set2(257, d.num("B255") + d.num("B254") + d.num("B256"), d.num("C255") + d.num("C254") + d.num("C256"));
        set2(258, t.bac, t.bac);
        set2(259, d.num("B258") - d.num("B257"), d.num("C258") - d.num("C257"));
        if (cp) set2(260, d.n("B172"), d.n("B172")); else setNa2(260);
        set2(261, cp ? d.num("B257") + d.num("B260") : d.num("B257"), cp ? d.num("C257") + d.num("C260") : d.num("C257"));
        set2(262, cp ? d.num("B237") : t.bac, cp ? d.num("B237") : t.bac);
        set2(263, d.num("B262") - d.num("B261"), d.num("C262") - d.num("C261"));
        if (cp) {
            double ec = Math.max(0, d.num("B8") - d.n("B170"));
            set2(264, ec, ec);
            set2(265, Math.max(0, d.num("B257") - ec), Math.max(0, d.num("C257") - ec));
            set2(266, d.num("B260") - d.num("B265"), d.num("C260") - d.num("C265"));
            set2(267, d.num("B257") == 0 ? 0 : d.num("B266") / d.num("B257"), d.num("C257") == 0 ? 0 : d.num("C266") / d.num("C257"));
        } else {
            setNa2(264); setNa2(265);
            if (ffp) {
                set2(266, d.num("B8") - d.num("B257"), d.num("B8") - d.num("C257"));
                set2(267, d.num("B8") == 0 ? 0 : d.num("B266") / d.num("B8"), d.num("B8") == 0 ? 0 : d.num("C266") / d.num("B8"));
            } else { setNa2(266); setNa2(267); }
        }
        set2(268, d.num("B8"), d.num("B8"));
        set2(269, d.num("B268") - d.num("B261"), d.num("C268") - d.num("C261"));
        set2(270, d.num("B58"), d.num("B58"));
        set2(271, d.num("B261") + d.num("B270"), d.num("C261") + d.num("C270"));
        set2(272, d.num("B268") - d.num("B271"), d.num("C268") - d.num("C271"));
        if (d.n("B60") == 0) setNa2(273); else set2(273, d.num("B60") - d.num("B271"), d.num("B60") - d.num("C271"));
    }
    private void set2(int row, double b, double c) {
        g.set("B" + row, b); g.set("C" + row, c); g.set("D" + row, c - b);
    }
    private void setNa2(int row) { g.set("B" + row, NA); g.set("C" + row, NA); g.set("D" + row, ""); }

    // ---------------- FUNDING AND LIMITATION OF COST (182-200) ----------------
    private void funding() {
        Grid d = g;
        if (ffp) {
            for (int r = 185; r <= 200; r++) if (r != 198) d.set("B" + r, NA);
            d.set("B184", "None (FFP)");
            d.set("B198", NA);
            return;
        }
        double thr = t.notifyThreshold, win = t.lookAheadDays;
        String pct = Math.round(thr * 100) + "%";
        d.set("B184", tm ? "FAR 52.232-7(c) — " + pct + " of ceiling price"
                : lof ? "FAR 52.232-22 Limitation of Funds — " + pct + " of funds allotted"
                : "FAR 52.232-20 Limitation of Cost — " + pct + " of estimated cost");
        double basis = lof ? d.num("B18") : d.num("B16");
        d.set("B185", basis);
        double inc = d.num("B33") + (cp && "Y".equals(p.includeFeeInFundsTest) ? d.n("B169") : 0);
        d.set("B186", inc);
        d.set("B187", basis == 0 ? (Object) NA : inc / basis);
        int lb = 0;
        for (int k = 1; k <= P; k++) if (t.pend[k] <= dd - n(p.burnLookbackDays)) lb++;
        d.set("B188", lb);
        d.set("B189", t.pend[lb]);
        d.set("B190", t.ac[lb]);
        double burn = dd - t.pend[lb] <= 0 ? 0 : (d.num("B33") - t.ac[lb]) / (dd - t.pend[lb]) * win;
        d.set("B191", burn);
        double fc = 0;
        for (int k = 1; k <= P; k++) if (t.pend[k] <= dd + win && k > asOf) fc += f.cost[k];
        d.set("B192", fc);
        double used = Math.max(burn, fc);
        d.set("B193", used);
        d.set("B194", basis == 0 ? (Object) NA : (inc + used) / basis);
        d.set("B195", basis == 0 ? (Object) NA : (inc + used >= thr * basis ? "NOTIFY" : "OK"));
        Object b196;
        if (basis == 0) b196 = NA;
        else if (inc >= thr * basis) b196 = dd;
        else if (used <= 0) b196 = "not reached";
        else b196 = Math.floor(dd + (thr * basis - inc) / (used / win));
        d.set("B196", b196);
        d.set("B197", b196 instanceof Double ? (Object) ((Double) b196 - win) : NA);
        if (cp) {
            double b12 = d.num("B12");
            d.set("B198", d.num("B55") > b12 ? "OVERRUN" : d.num("B76") < b12 * (1 - n(p.underrunTrigger)) ? "UNDERRUN" : "OK");
        } else d.set("B198", NA);
        d.set("B199", Math.max(0, d.num("B76") + (cp ? d.n("B172") : 0) - d.num("B18")));
        d.set("B200", d.num("B10") - d.num("B18"));
    }

    // ---------------- GROWTH (202-212) ----------------
    private void growth() {
        Grid d = g;
        double count = 0, ident = 0, sub = 0, appr = 0, rej = 0;
        for (ConditionReport c : p.crs) {
            boolean impact = startsWithCi(c.tag, "Cost impact");
            if (impact && onOrBefore(c.identified, dd)) { count++; ident += n(c.estimate); }
            if (impact && onOrBefore(c.submitted, dd)) sub += n(c.estimate);
            if (onOrBefore(c.approved, dd)) appr += n(c.approvedAmount);
            if (impact && onOrBefore(c.rejected, dd)) rej += n(c.estimate);
        }
        d.set("B204", count); d.set("B205", ident); d.set("B206", sub); d.set("B207", appr); d.set("B208", rej);
        d.set("B209", ident - sub); d.set("B210", sub - appr - rej); d.set("B211", ident - appr - rej);
        d.set("B212", d.num("B16") == 0 ? (Object) NA : d.num("B211") / d.num("B16"));
    }

    // ---------------- NARRATIVE, DATA IN HAND (214-228) ----------------
    private void narrativeAndData() {
        Grid d = g;
        d.set("B216", t.topRisk[asOf]); d.set("B217", t.milestone[asOf]); d.set("B218", t.milestoneDate[asOf]); d.set("B219", t.commentary[asOf]);
        d.set("B223", t.lastRep);
        int prelim = 0; double firstPrelim = -1, lastPrelim = 0, lastClose = 0; boolean anyClose = false;
        for (int k = 1; k <= P; k++) {
            if (t.prelimWeek[k] == 1 && firstPrelim < 0) firstPrelim = t.pend[k];
            if (t.prelimWeek[k] == 1 && k <= asOf) { prelim++; lastPrelim = Math.max(lastPrelim, t.pend[k]); }
            if (t.closeWeek[k] == 1 && k <= asOf) { anyClose = true; lastClose = Math.max(lastClose, t.pend[k]); }
        }
        d.set("B224", prelim);
        d.set("B225", prelim == 0 ? (Object) "none" : firstPrelim);
        d.set("B226", prelim == 0 ? (Object) "none" : lastPrelim);
        d.set("B227", anyClose ? (Object) lastClose : "none marked");
    }

    // ---------------- BY COST TYPE (135-147) ----------------
    private void byCostType() {
        Grid d = g;
        String[] cols = {"B", "C", "D", "E", "F", "G", "I", "J", "K", "L", "M", "O"};
        String[] src = {"E", "G", "H", "O", "P", "Q", "K", "L", "C", "D", "S", "U"};
        double[] listed = new double[cols.length];
        for (int ty = 0; ty < Project.COST_TYPES; ty++) {
            int r = TYPE_ROW + ty;
            String name = p.costTypeName[ty];
            if (blank(name)) {
                d.set("A" + r, "");
                for (String c : cols) d.set(c + r, "");
                d.set("H" + r, ""); d.set("N" + r, "");
                continue;
            }
            d.set("A" + r, name);
            for (int c = 0; c < cols.length; c++) {
                double s = 0;
                for (int i = 0; i < NL; i++)
                    if (eqCi(p.lines.get(i).costType, name)) s += g.n(src[c] + (LINE_ROW + i));
                d.set(cols[c] + r, s);
                listed[c] += s;
            }
            d.set("H" + r, d.num("B" + r) == 0 ? (Object) "" : d.num("D" + r) / d.num("B" + r));
            d.set("N" + r, ffp ? (Object) "" : n(p.costTypeFee[ty]));
        }
        // total row 147, open commitments row 146, unlisted row 145
        d.set("E146", d.get("O132")); d.set("F146", d.get("P132")); d.set("G146", d.get("Q132"));
        String[] tot = {"E133", "G133", "H133", "O133", "P133", "Q133", "K133", "L133", "C133", "D133", "S133", "U133"};
        for (int c = 0; c < cols.length; c++) {
            double total = d.n(tot[c]);
            d.set(cols[c] + "147", total);
            d.set(cols[c] + "145", total - listed[c] - d.n(cols[c] + "146"));
        }
        d.set("H147", d.n("B147") == 0 ? (Object) "" : d.num("D147") / d.num("B147"));
    }

    // ---------------- BY CLIN (149-160) ----------------
    private void byClin() {
        Grid d = g;
        double thr = t.notifyThreshold;
        for (int c = 0; c < Project.MAX_CLINS; c++) {
            int r = CLIN_ROW + c;
            Clin cl = c < p.clins.size() ? p.clins.get(c) : null;
            if (cl == null || blank(cl.clin)) {
                for (char ch = 'A'; ch <= 'S'; ch++) if (ch != 'C') d.set(ch + "" + r, "");
                continue;
            }
            String key = clinKey(cl.clin);
            d.set("A" + r, cl.clin instanceof Number ? (Object) ((Number) cl.clin).doubleValue() : cl.clin);
            d.set("B" + r, str(cl.description));
            double limit = (ffp ? n(cl.ffpPrice) : tm ? n(cl.ceiling) : n(cl.estCost)) + sumMods(typeClin(EST_COST, key), true);
            double funds = sumMods(typeClin(type("Funding allotment"), key), true);
            d.set("D" + r, limit); d.set("E" + r, funds);
            double bud = 0, acc = 0, evc = 0, eac = 0, ini = 0, gro = 0, risk = 0, fee = 0, res = 0;
            for (int i = 0; i < NL; i++) {
                if (!t.clinKey[i].equalsIgnoreCase(key)) continue;
                int lr = LINE_ROW + i;
                bud += t.budget[i];
                acc += d.n("H" + lr); evc += d.n("G" + lr); eac += d.n("P" + lr); ini += d.n("C" + lr); gro += d.n("D" + lr);
                risk += d.n("S" + lr); fee += d.n("U" + lr); res += d.n("U" + (RES_LINE_ROW + i));
            }
            d.set("F" + r, bud); d.set("G" + r, acc); d.set("H" + r, evc); d.set("I" + r, eac);
            double basis = lof ? funds : limit;
            if (ffp) { d.set("J" + r, ""); d.set("K" + r, ""); d.set("L" + r, ""); d.set("M" + r, ""); }
            else {
                d.set("J" + r, basis == 0 ? (Object) "" : acc / basis);
                double la = d.num("B33") == 0 ? 0 : d.n("B193") * acc / d.num("B33");
                d.set("K" + r, la);
                d.set("L" + r, basis == 0 ? (Object) "" : (acc + la >= thr * basis ? "NOTIFY" : "OK"));
                d.set("M" + r, basis - acc);
            }
            d.set("N" + r, ini); d.set("O" + r, gro); d.set("P" + r, risk); d.set("Q" + r, fee); d.set("R" + r, res); d.set("S" + r, eac + res);
        }
    }

    // ---------------- BY CHARGE CODE (320-362) ----------------
    private void byChargeCode() {
        Grid d = g;
        List<String> codes = new ArrayList<String>();
        for (int i = 0; i < NL; i++) {
            String c = p.lines.get(i).code;
            if (blank(c)) continue;
            boolean seen = false;
            for (String s : codes) if (s.equalsIgnoreCase(c)) seen = true;
            if (!seen) codes.add(c);
        }
        String[] cols = {"C", "D", "E", "G", "H", "I", "K", "L", "M", "O", "P", "Q", "R", "S", "U"};
        double[] tot = new double[cols.length + 1];
        for (int k = 0; k < NL; k++) {
            int r = CODE_ROW + k;
            if (k >= codes.size()) {
                for (char ch = 'A'; ch <= 'U'; ch++) d.set(ch + "" + r, "");
                continue;
            }
            String code = codes.get(k);
            d.set("A" + r, code);
            int rows = 0;
            List<String> types = new ArrayList<String>();
            double res = 0;
            double[] s = new double[cols.length];
            for (int i = 0; i < NL; i++) {
                Line l = p.lines.get(i);
                if (!eqCi(l.code, code)) continue;
                rows++;
                if (!blank(l.costType)) {
                    boolean dup = false;
                    for (String ty : types) if (ty.equalsIgnoreCase(l.costType)) dup = true;
                    if (!dup) types.add(l.costType);
                }
                for (int c = 0; c < cols.length; c++) s[c] += d.n(cols[c] + (LINE_ROW + i));
                res += d.n("U" + (RES_LINE_ROW + i));
            }
            d.set("B" + r, rows);
            for (int c = 0; c < cols.length; c++) { d.set(cols[c] + r, s[c]); tot[c] += s[c]; }
            d.set("F" + r, s[2] == 0 ? 0 : s[3] / s[2]);
            d.set("J" + r, s[4] <= 0 ? (Object) "" : s[3] / s[4]);
            d.set("N" + r, types.size());
            d.set("T" + r, res); tot[cols.length] += res;
        }
        for (int c = 0; c < cols.length; c++) d.set(cols[c] + "362", tot[c]);
        d.set("T362", tot[cols.length]);
        d.set("F362", tot[2] == 0 ? 0 : tot[3] / tot[2]);
        d.set("J362", tot[4] <= 0 ? (Object) "" : tot[3] / tot[4]);
    }

    // ---------------- BY CLIN AND COST TYPE (364-406) ----------------
    private void byClinAndType() {
        Grid d = g;
        int[] x = new int[NL], y = new int[NL];
        List<Integer> keys = new ArrayList<Integer>();
        for (int i = 0; i < NL; i++) {
            Line l = p.lines.get(i);
            x[i] = 0;
            if (!t.clinKey[i].isEmpty())
                for (int c = 0; c < Project.MAX_CLINS && c < p.clins.size(); c++)
                    if (!blank(p.clins.get(c).clin) && clinKey(p.clins.get(c).clin).equalsIgnoreCase(t.clinKey[i])) { x[i] = c + 1; break; }
            y[i] = 0;
            if (!blank(l.costType))
                for (int ty = 0; ty < Project.COST_TYPES; ty++)
                    if (!blank(p.costTypeName[ty]) && p.costTypeName[ty].equalsIgnoreCase(l.costType)) { y[i] = ty + 1; break; }
            d.set("X" + (LINE_ROW + i), x[i]); d.set("Y" + (LINE_ROW + i), y[i]);
            if (!l.isNamed()) continue;
            int z = (x[i] == 0 ? 99 : x[i]) * 100 + y[i];
            if (!keys.contains(z)) keys.add(z);
        }
        java.util.Collections.sort(keys);
        String[] cols = {"C", "D", "E", "G", "H", "I", "K", "L", "M", "O", "P", "Q", "R", "S", "U"};
        double[] tot = new double[cols.length + 2];
        for (int k = 0; k < NL; k++) {
            int r = CLIN_TYPE_ROW + k;
            if (k >= keys.size()) {
                for (char ch = 'A'; ch <= 'U'; ch++) d.set(ch + "" + r, "");
                d.set("W" + r, ""); d.set("X" + r, "");
                continue;
            }
            int z = keys.get(k);
            // W/X hold the CLIN and cost type numbers; a line with no CLIN sorts last but keeps CLIN # 0
            int cx = z / 100 == 99 ? 0 : z / 100, ty = z % 100;
            d.set("W" + r, cx); d.set("X" + r, ty);
            d.set("A" + r, cx == 0 ? "(no CLIN picked)" : clinKey(p.clins.get(cx - 1).clin));
            d.set("B" + r, ty == 0 ? "(no cost type)" : p.costTypeName[ty - 1]);
            double[] s = new double[cols.length];
            int rows = 0; double res = 0;
            for (int i = 0; i < NL; i++) {
                if (x[i] != cx || y[i] != ty) continue;
                for (int c = 0; c < cols.length; c++) s[c] += d.n(cols[c] + (LINE_ROW + i));
                res += d.n("U" + (RES_LINE_ROW + i));
                if (p.lines.get(i).isNamed()) rows++;
            }
            for (int c = 0; c < cols.length; c++) { d.set(cols[c] + r, s[c]); tot[c] += s[c]; }
            d.set("F" + r, s[2] == 0 ? 0 : s[3] / s[2]);
            d.set("J" + r, s[4] <= 0 ? (Object) "" : s[3] / s[4]);
            d.set("N" + r, rows); d.set("T" + r, res);
            tot[cols.length] += rows; tot[cols.length + 1] += res;
        }
        for (int c = 0; c < cols.length; c++) d.set(cols[c] + "406", tot[c]);
        d.set("N406", tot[cols.length]); d.set("T406", tot[cols.length + 1]);
        d.set("F406", tot[2] == 0 ? 0 : tot[3] / tot[2]);
        d.set("J406", tot[4] <= 0 ? (Object) "" : tot[3] / tot[4]);
    }

    // ---------------- PROFIT AND FEE PERCENTAGES (409-427) ----------------
    private void percentages() {
        Grid d = g;
        double ac = d.num("B33");
        Object b411 = cp ? d.get("B169") : d.get("B175");
        d.set("B411", b411); d.set("C411", b411);
        d.set("B412", cp ? NA : d.get("B176")); d.set("C412", cp ? NA : d.get("B176"));
        Object b413 = cp ? (ac == 0 ? (Object) NA : d.num("B169") / ac) : NA;
        d.set("B413", b413); d.set("C413", b413);
        double labor = 0, laborEtc = 0, laborBud = 0;
        for (int i = 0; i < NL; i++) {
            if (t.budgetHours[i] > 0 || t.hrs[i][asOf] > 0) {
                labor += t.cost[i][asOf]; laborEtc += n(f.estimate[i]); laborBud += t.budget[i];
            }
        }
        d.set("B414", labor); d.set("C414", labor);
        Object b415 = cp ? (labor == 0 ? (Object) NA : d.num("B169") / labor) : NA;
        d.set("B415", b415); d.set("C415", b415);
        d.set("B416", d.get("B266")); d.set("C416", d.get("C266"));
        d.set("B417", ffp ? d.get("B267") : NA); d.set("C417", ffp ? d.get("C267") : NA);
        d.set("B418", d.get("B257")); d.set("C418", d.get("C257"));
        d.set("B419", cp ? d.get("B267") : NA); d.set("C419", cp ? d.get("C267") : NA);
        d.set("B420", labor + laborEtc); d.set("C420", labor + laborEtc + d.n("C77"));
        d.set("B421", cp ? (d.n("B420") == 0 ? (Object) NA : d.num("B266") / d.num("B420")) : NA);
        d.set("C421", cp ? (d.n("C420") == 0 ? (Object) NA : d.num("C266") / d.num("C420")) : NA);
        d.set("B422", ffp ? d.get("B272") : NA); d.set("C422", ffp ? d.get("C272") : NA);
        d.set("B423", ffp ? (d.n("B268") == 0 ? (Object) NA : d.num("B272") / d.num("B268")) : NA);
        d.set("C423", ffp ? (d.n("C268") == 0 ? (Object) NA : d.num("C272") / d.num("C268")) : NA);
        d.set("B424", d.get("B179")); d.set("C424", d.get("B179"));
        Object b425 = d.isNum("B179") ? (d.n("B8") == 0 ? (Object) NA : d.num("B179") / d.num("B8")) : NA;
        d.set("B425", b425); d.set("C425", b425);
        d.set("B426", laborBud); d.set("C426", laborBud);
        Object b427 = cp ? (laborBud == 0 ? (Object) NA : d.n("B170") / laborBud) : NA;
        d.set("B427", b427); d.set("C427", b427);
    }

    // ---------------- COST FUNDED WITHOUT FEE (429-441) ----------------
    private void noFee() {
        Grid d = g;
        d.set("B437", d.get("B211"));
        double nf = 0;
        for (ConditionReport c : p.crs) {
            if (!eqCi(c.tag, "Cost impact (no fee)")) continue;
            if (onOrBefore(c.identified, dd)) nf += n(c.estimate);
            if (onOrBefore(c.approved, dd)) nf -= n(c.approvedAmount);
            if (onOrBefore(c.rejected, dd)) nf -= n(c.estimate);
        }
        d.set("B438", nf);
        d.set("B439", d.num("B437") - nf);
        d.set("B440", cp ? (Object) (Math.max(0, d.num("B439")) * d.num("B435")) : NA);
        d.set("B441", cp ? (Object) (d.num("B8") + d.num("B437") + d.num("B440")) : NA);
    }
}
