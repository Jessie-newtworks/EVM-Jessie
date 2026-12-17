package org.evmtracker.io;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellReference;
import org.evmtracker.model.Clin;
import org.evmtracker.model.ConditionReport;
import org.evmtracker.model.Line;
import org.evmtracker.model.Mod;
import org.evmtracker.model.Project;

import java.io.File;
import java.io.IOException;

/** Reads the typed (input) cells of a Contract Performance Tracker v7.x workbook into a {@link Project}. */
public final class TemplateReader {
    private TemplateReader() {}

    /** Column J = period 1 on Baseline, Weekly, Forecast and Timeline. */
    public static final int FIRST_PERIOD_COL = 9;

    public static Project read(File file) throws IOException {
        Workbook wb = WorkbookFactory.create(file, null, true);
        try {
            return read(wb);
        } finally {
            wb.close();
        }
    }

    public static Project read(Workbook wb) {
        Project p = new Project();
        readSetup(sheet(wb, "Setup"), p);
        readClins(sheet(wb, "CLINs"), p);
        readLines(sheet(wb, "Lines"), p);
        readMods(sheet(wb, "Mods"), p);
        readCrs(sheet(wb, "CR_Log"), p);
        readBaseline(sheet(wb, "Baseline"), p);
        readWeekly(sheet(wb, "Weekly"), p);
        readForecast(sheet(wb, "Forecast"), p);
        return p;
    }

    static Sheet sheet(Workbook wb, String name) {
        Sheet s = wb.getSheet(name);
        if (s == null) throw new IllegalArgumentException("This file has no '" + name + "' sheet: it is not a Contract Performance Tracker workbook.");
        return s;
    }

    // ---- cell access ----
    static Cell cell(Sheet s, String addr) {
        CellReference r = new CellReference(addr);
        return cell(s, r.getRow(), r.getCol());
    }
    static Cell cell(Sheet s, int row, int col) {
        Row r = s.getRow(row);
        return r == null ? null : r.getCell(col);
    }
    /** The value of a cell: Double, String or Boolean; null when blank or empty text. */
    static Object value(Cell c) {
        if (c == null) return null;
        CellType t = c.getCellType();
        if (t == CellType.FORMULA) t = c.getCachedFormulaResultType();
        switch (t) {
            case NUMERIC: return c.getNumericCellValue();
            case STRING: {
                String v = c.getStringCellValue();
                return v == null || v.isEmpty() ? null : v;
            }
            case BOOLEAN: return c.getBooleanCellValue();
            default: return null;
        }
    }
    static Double num(Cell c) {
        Object v = value(c);
        if (v instanceof Double) return (Double) v;
        if (v instanceof String) {
            try { return Double.valueOf(((String) v).trim().replace(",", "").replace("$", "")); } catch (NumberFormatException e) { return null; }
        }
        return null;
    }
    static String text(Cell c) {
        Object v = value(c);
        if (v == null) return null;
        if (v instanceof Double) {
            double d = (Double) v;
            return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
        }
        return v.toString();
    }
    static Double num(Sheet s, String a) { return num(cell(s, a)); }
    static String text(Sheet s, String a) { return text(cell(s, a)); }
    static Object raw(Sheet s, int row, int col) { return value(cell(s, row, col)); }

    // ---- sheets ----
    static void readSetup(Sheet s, Project p) {
        String ct = text(s, "B7");
        if (ct != null) p.contractType = ct;
        p.contractNo = text(s, "B8"); p.customer = text(s, "B9"); p.description = text(s, "B10");
        p.popStart = num(s, "B11"); p.popEnd = num(s, "B12"); p.incrementallyFunded = text(s, "B13");
        p.ffpPrice = num(s, "B14"); p.estCost = num(s, "B15"); p.fixedFee = num(s, "B16"); p.ceiling = num(s, "B17");
        p.loeHours = num(s, "B18"); p.ffpRevenueMethod = text(s, "B19");
        p.program = text(s, "B21"); p.projectManager = text(s, "B22"); p.projectStatus = text(s, "B23");
        p.defaultRate = num(s, "B24"); p.baselineApproved = num(s, "B25");
        p.hoursBasis = text(s, "B27"); p.costBasis = text(s, "B28"); p.unitsBasis = text(s, "B29");
        p.frequency = text(s, "B31"); p.weekEndingDay = text(s, "B32"); p.firstEndOverride = num(s, "B33");
        p.notifyThreshold = num(s, "B35"); p.lookAheadDays = num(s, "B36"); p.burnLookbackDays = num(s, "B37");
        p.includeFeeInFundsTest = text(s, "B38"); p.underrunTrigger = num(s, "B39");
        p.viewAsOfPeriod = num(s, "B41"); p.checkCostJump = num(s, "B42"); p.checkStaleWindow = num(s, "B43");
        for (int i = 0; i < Project.COST_TYPES; i++) {
            p.costTypeName[i] = text(cell(s, 45 + i, 1));
            p.costTypeFee[i] = num(cell(s, 45 + i, 2));
        }
        p.reserveFactor = num(s, "B55"); p.fiscalYearStartMonth = text(s, "B56");
        for (int i = 0; i < Project.RESERVE_YEARS; i++) p.escalation[i] = num(cell(s, 57 + i, 1));
        p.templateVersion = text(s, "B82");
        p.reserveOnOdc = text(s, "B85"); p.reserveOnCommitments = text(s, "B86"); p.reserveOnFee = text(s, "B87");
    }

    static void readClins(Sheet s, Project p) {
        for (int r = 4; r < 4 + Project.MAX_CLINS; r++) {
            Clin c = new Clin();
            c.clin = raw(s, r, 0); c.description = text(cell(s, r, 1)); c.scope = text(cell(s, r, 2));
            c.ffpPrice = num(cell(s, r, 3)); c.estCost = num(cell(s, r, 4)); c.fixedFee = num(cell(s, r, 5));
            c.ceiling = num(cell(s, r, 6)); c.loeHours = num(cell(s, r, 7));
            p.clins.add(c);
        }
    }

    static void readLines(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            int r = 5 + i;
            Line l = p.lines.get(i);
            l.code = text(cell(s, r, 1)); l.description = text(cell(s, r, 2)); l.clin = raw(s, r, 3);
            l.costType = text(cell(s, r, 4)); l.earnedBy = text(cell(s, r, 5)); l.totalUnits = num(cell(s, r, 6));
            l.baselineStart = num(cell(s, r, 7)); l.baselineFinish = num(cell(s, r, 8));
            l.initialHours = num(cell(s, r, 9)); l.initialBudget = num(cell(s, r, 10));
            l.growthHours = num(cell(s, r, 11)); l.growthBudget = num(cell(s, r, 12));
            l.feeOverride = num(cell(s, r, 15)); l.notes = text(cell(s, r, 17));
        }
    }

    static Mod mod(Sheet s, int r, int c0) {
        Mod m = new Mod();
        m.date = num(cell(s, r, c0)); m.ref = text(cell(s, r, c0 + 1)); m.type = text(cell(s, r, c0 + 2));
        m.clin = raw(s, r, c0 + 3); m.amount = num(cell(s, r, c0 + 4)); m.crNo = text(cell(s, r, c0 + 5));
        m.notes = text(cell(s, r, c0 + 6));
        return m;
    }
    static boolean empty(Mod m) {
        return m.date == null && m.ref == null && m.type == null && m.clin == null && m.amount == null && m.crNo == null && m.notes == null;
    }
    static void readMods(Sheet s, Project p) {
        for (int r = 4; r < 4 + Project.MAX_MODS; r++) { Mod m = mod(s, r, 0); if (!empty(m)) p.mods.add(m); }
        for (int r = 4; r < 14; r++) { Mod m = mod(s, r, 9); if (!empty(m)) p.parkedMods.add(m); }
    }

    static void readCrs(Sheet s, Project p) {
        for (int r = 5; r < 5 + Project.MAX_CRS; r++) {
            ConditionReport c = new ConditionReport();
            c.crNo = text(cell(s, r, 0)); c.identified = num(cell(s, r, 1)); c.unit = text(cell(s, r, 2));
            c.clin = raw(s, r, 3); c.code = text(cell(s, r, 4)); c.description = text(cell(s, r, 5));
            c.tag = text(cell(s, r, 6)); c.estimate = num(cell(s, r, 7)); c.status = text(cell(s, r, 8));
            c.rccNo = text(cell(s, r, 9)); c.submitted = num(cell(s, r, 10)); c.modNo = text(cell(s, r, 11));
            c.approvedAmount = num(cell(s, r, 12)); c.approved = num(cell(s, r, 13)); c.rejected = num(cell(s, r, 14));
            c.notes = text(cell(s, r, 15));
            boolean any = c.crNo != null || c.identified != null || c.unit != null || c.clin != null || c.code != null
                    || c.description != null || c.tag != null || c.estimate != null || c.status != null || c.rccNo != null
                    || c.submitted != null || c.modNo != null || c.approvedAmount != null || c.approved != null
                    || c.rejected != null || c.notes != null;
            if (any) p.crs.add(c);
        }
    }

    static void periodRow(Sheet s, int row, Double[] target) {
        Row r = s.getRow(row);
        if (r == null) return;
        for (int k = 1; k <= Project.PERIODS; k++) target[k] = num(r.getCell(FIRST_PERIOD_COL + k - 1));
    }
    static void periodRowText(Sheet s, int row, String[] target) {
        Row r = s.getRow(row);
        if (r == null) return;
        for (int k = 1; k <= Project.PERIODS; k++) target[k] = text(r.getCell(FIRST_PERIOD_COL + k - 1));
    }

    static void readBaseline(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) periodRow(s, 7 + i, p.lines.get(i).baseline);
    }

    static void readWeekly(Sheet s, Project p) {
        periodRowText(s, 7, p.closeWeek);
        periodRowText(s, 8, p.preliminary);
        for (int i = 0; i < Project.MAX_LINES; i++) {
            Line l = p.lines.get(i);
            periodRow(s, 10 + i, l.hours);
            periodRow(s, 95 + i, l.cost);
            periodRow(s, 186 + i, l.progress);
        }
        periodRow(s, 180, p.openCommitments);
        periodRow(s, 181, p.financeEac);
        periodRow(s, 182, p.billedLabor);
        periodRow(s, 269, p.forecastFinish);
        periodRowText(s, 270, p.topRisk);
        periodRowText(s, 271, p.nextMilestone);
        periodRow(s, 272, p.nextMilestoneDate);
        periodRowText(s, 273, p.commentary);
    }

    static void readForecast(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            Line l = p.lines.get(i);
            int r = 7 + i;
            l.rateOverride = num(cell(s, r, 4));
            l.typedEtc = num(cell(s, r, 5));
            periodRow(s, r, l.toGo);
        }
    }
}
