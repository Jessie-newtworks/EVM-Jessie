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
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Reads the typed (input) cells of a Contract Performance Tracker v7.x workbook into a {@link Project}. */
public final class TemplateReader {
    private static final Logger LOG = LogManager.getLogger(TemplateReader.class);
    private TemplateReader() {}

    /** Column J = period 1 on Baseline, Weekly, Forecast and Timeline. */
    public static final int FIRST_PERIOD_COL = 9;

    /** The sheets that hold typed (input) cells: the only ones the app reads. */
    public static final String[] INPUT_SHEETS = {"Setup", "CLINs", "Lines", "Mods", "CR_Log", "Baseline", "Weekly", "Forecast"};

    /**
     * Reads a tracker file. Only the input sheets are parsed, streamed straight from the file
     * ({@link StreamingSheets}), which is several times faster and needs a fraction of the memory of loading the
     * whole workbook. If the file cannot be streamed (an unusual package), the whole workbook is loaded instead.
     */
    public static Project read(File file) throws IOException {
        Map<String, Cells> sheets;
        try {
            sheets = StreamingSheets.read(file, INPUT_SHEETS);
        } catch (IOException | RuntimeException streamFailed) {
            LOG.warn("Could not stream " + file + " (" + streamFailed + "); loading the whole workbook instead");
            Workbook wb = WorkbookFactory.create(file, null, true);
            try {
                return read(wb);
            } finally {
                wb.close();
            }
        }
        return read(name -> sheets.get(name));
    }

    /** Reads from a workbook already loaded with POI (used by the tests and as the fallback). */
    public static Project read(Workbook wb) {
        return read(name -> { Sheet s = wb.getSheet(name); return s == null ? null : poi(s); });
    }

    static Project read(java.util.function.Function<String, Cells> sheets) {
        Project p = new Project();
        readSetup(sheet(sheets, "Setup"), p);
        readClins(sheet(sheets, "CLINs"), p);
        readLines(sheet(sheets, "Lines"), p);
        readMods(sheet(sheets, "Mods"), p);
        readCrs(sheet(sheets, "CR_Log"), p);
        readBaseline(sheet(sheets, "Baseline"), p);
        readWeekly(sheet(sheets, "Weekly"), p);
        readForecast(sheet(sheets, "Forecast"), p);
        return p;
    }

    /**
     * The values of one sheet's cells (0-based row and column): Double, String or Boolean, the cached result for a
     * formula, and null when blank, empty text or an error.
     */
    public interface Cells { Object value(int row, int col); }

    static Cells poi(Sheet s) {
        return (row, col) -> {
            Row r = s.getRow(row);
            return value(r == null ? null : r.getCell(col));
        };
    }

    private static Cells sheet(java.util.function.Function<String, Cells> sheets, String name) {
        Cells c = sheets.apply(name);
        if (c == null) throw new IllegalArgumentException("This file has no '" + name + "' sheet: it is not a Contract Performance Tracker workbook.");
        return c;
    }

    static Sheet sheet(Workbook wb, String name) {
        Sheet s = wb.getSheet(name);
        if (s == null) throw new IllegalArgumentException("This file has no '" + name + "' sheet: it is not a Contract Performance Tracker workbook.");
        return s;
    }

    // ---- cell access ----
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
    static Double num(Object v) {
        if (v instanceof Double) return (Double) v;
        if (v instanceof String) {
            try { return Double.valueOf(((String) v).trim().replace(",", "").replace("$", "")); } catch (NumberFormatException e) { return null; }
        }
        return null;
    }
    static String text(Object v) {
        if (v == null) return null;
        if (v instanceof Double) {
            double d = (Double) v;
            return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
        }
        return v.toString();
    }
    static Object raw(Cells s, int row, int col) { return s.value(row, col); }
    static Object raw(Cells s, String addr) { CellReference r = new CellReference(addr); return s.value(r.getRow(), r.getCol()); }
    static Double num(Cells s, String a) { return num(raw(s, a)); }
    static String text(Cells s, String a) { return text(raw(s, a)); }
    static Double num(Cells s, int row, int col) { return num(s.value(row, col)); }
    static String text(Cells s, int row, int col) { return text(s.value(row, col)); }

    // ---- sheets ----
    static void readSetup(Cells s, Project p) {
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
            p.costTypeName[i] = text(s, 45 + i, 1);
            p.costTypeFee[i] = num(s, 45 + i, 2);
        }
        p.reserveFactor = num(s, "B55"); p.fiscalYearStartMonth = text(s, "B56");
        for (int i = 0; i < Project.RESERVE_YEARS; i++) p.escalation[i] = num(s, 57 + i, 1);
        p.templateVersion = text(s, "B82");
        p.reserveOnOdc = text(s, "B85"); p.reserveOnCommitments = text(s, "B86"); p.reserveOnFee = text(s, "B87");
    }

    static void readClins(Cells s, Project p) {
        for (int r = 4; r < 4 + Project.MAX_CLINS; r++) {
            Clin c = new Clin();
            c.clin = raw(s, r, 0); c.description = text(s, r, 1); c.scope = text(s, r, 2);
            c.ffpPrice = num(s, r, 3); c.estCost = num(s, r, 4); c.fixedFee = num(s, r, 5);
            c.ceiling = num(s, r, 6); c.loeHours = num(s, r, 7);
            p.clins.add(c);
        }
    }

    static void readLines(Cells s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            int r = 5 + i;
            Line l = p.lines.get(i);
            l.code = text(s, r, 1); l.description = text(s, r, 2); l.clin = raw(s, r, 3);
            l.costType = text(s, r, 4); l.earnedBy = text(s, r, 5); l.totalUnits = num(s, r, 6);
            l.baselineStart = num(s, r, 7); l.baselineFinish = num(s, r, 8);
            l.initialHours = num(s, r, 9); l.initialBudget = num(s, r, 10);
            l.growthHours = num(s, r, 11); l.growthBudget = num(s, r, 12);
            l.feeOverride = num(s, r, 15); l.notes = text(s, r, 17);
        }
    }

    static Mod mod(Cells s, int r, int c0) {
        Mod m = new Mod();
        m.date = num(s, r, c0); m.ref = text(s, r, c0 + 1); m.type = text(s, r, c0 + 2);
        m.clin = raw(s, r, c0 + 3); m.amount = num(s, r, c0 + 4); m.crNo = text(s, r, c0 + 5);
        m.notes = text(s, r, c0 + 6);
        return m;
    }
    static boolean empty(Mod m) {
        return m.date == null && m.ref == null && m.type == null && m.clin == null && m.amount == null && m.crNo == null && m.notes == null;
    }
    static void readMods(Cells s, Project p) {
        for (int r = 4; r < 4 + Project.MAX_MODS; r++) { Mod m = mod(s, r, 0); if (!empty(m)) p.mods.add(m); }
        for (int r = 4; r < 14; r++) { Mod m = mod(s, r, 9); if (!empty(m)) p.parkedMods.add(m); }
    }

    static void readCrs(Cells s, Project p) {
        for (int r = 5; r < 5 + Project.MAX_CRS; r++) {
            ConditionReport c = new ConditionReport();
            c.crNo = text(s, r, 0); c.identified = num(s, r, 1); c.unit = text(s, r, 2);
            c.clin = raw(s, r, 3); c.code = text(s, r, 4); c.description = text(s, r, 5);
            c.tag = text(s, r, 6); c.estimate = num(s, r, 7); c.status = text(s, r, 8);
            c.rccNo = text(s, r, 9); c.submitted = num(s, r, 10); c.modNo = text(s, r, 11);
            c.approvedAmount = num(s, r, 12); c.approved = num(s, r, 13); c.rejected = num(s, r, 14);
            c.notes = text(s, r, 15);
            boolean any = c.crNo != null || c.identified != null || c.unit != null || c.clin != null || c.code != null
                    || c.description != null || c.tag != null || c.estimate != null || c.status != null || c.rccNo != null
                    || c.submitted != null || c.modNo != null || c.approvedAmount != null || c.approved != null
                    || c.rejected != null || c.notes != null;
            if (any) p.crs.add(c);
        }
    }

    static void periodRow(Cells s, int row, Double[] target) {
        for (int k = 1; k <= Project.PERIODS; k++) target[k] = num(s, row, FIRST_PERIOD_COL + k - 1);
    }
    static void periodRowText(Cells s, int row, String[] target) {
        for (int k = 1; k <= Project.PERIODS; k++) target[k] = text(s, row, FIRST_PERIOD_COL + k - 1);
    }

    static void readBaseline(Cells s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) periodRow(s, 7 + i, p.lines.get(i).baseline);
    }

    static void readWeekly(Cells s, Project p) {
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

    static void readForecast(Cells s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            Line l = p.lines.get(i);
            int r = 7 + i;
            l.rateOverride = num(s, r, 4);
            l.typedEtc = num(s, r, 5);
            periodRow(s, r, l.toGo);
        }
    }
}
