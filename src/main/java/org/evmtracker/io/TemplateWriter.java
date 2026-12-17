package org.evmtracker.io;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCell;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;
import org.evmtracker.model.Clin;
import org.evmtracker.model.ConditionReport;
import org.evmtracker.model.Line;
import org.evmtracker.model.Mod;
import org.evmtracker.model.Project;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Writes a {@link Project} back into the typed cells of a tracker workbook. Only input cells are touched:
 * formulas, formats, validation lists, protection and charts stay as they are, and Excel is told to
 * recalculate the whole workbook when it next opens the file.
 */
public final class TemplateWriter {
    private static final Logger LOG = LogManager.getLogger(TemplateWriter.class);
    private TemplateWriter() {}
    private static final int C0 = TemplateReader.FIRST_PERIOD_COL;

    /**
     * Saves the project into {@code file}. The current file is first copied to {@code backupDir}
     * (when not null); the new content is written to a temporary file beside it and then moved over it,
     * so a failure never leaves a half-written workbook.
     */
    public static void save(Project p, File file, File backupDir) throws IOException {
        XSSFWorkbook wb;
        InputStream in = new FileInputStream(file);
        try { wb = new XSSFWorkbook(in); } finally { in.close(); }
        try {
            write(p, wb);
            if (backupDir != null) {
                if (!backupDir.isDirectory() && !backupDir.mkdirs()) throw new IOException("Cannot create the backup folder " + backupDir);
                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
                String base = file.getName().replaceFirst("(?i)\\.xlsx$", "");
                Files.copy(file.toPath(), new File(backupDir, base + "_" + stamp + ".xlsx").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            File tmp = new File(file.getAbsoluteFile().getParentFile(), "." + file.getName() + ".saving");
            writeThenReplace(wb, tmp, file);
        } finally {
            wb.close();
        }
    }

    /** Writes to {@code tmp}, then swaps it in for {@code file}. On any failure the temporary file is removed. */
    private static void writeThenReplace(XSSFWorkbook wb, File tmp, File file) throws IOException {
        boolean done = false;
        try {
            OutputStream out = new FileOutputStream(tmp);
            try { wb.write(out); } finally { out.close(); }
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                // Some synced or network folders cannot replace a file in one step; fall back to a plain replace.
                LOG.warn("Could not replace " + file + " in one step (" + atomicFailed + "); replacing it directly");
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            done = true;
        } finally {
            if (!done && tmp.exists() && !tmp.delete()) LOG.warn("Could not remove the temporary file {}", tmp);
        }
    }

    public static void write(Project p, XSSFWorkbook wb) {
        writeSetup(TemplateReader.sheet(wb, "Setup"), p);
        writeClins(TemplateReader.sheet(wb, "CLINs"), p);
        writeLines(TemplateReader.sheet(wb, "Lines"), p);
        writeMods(TemplateReader.sheet(wb, "Mods"), p);
        writeCrs(TemplateReader.sheet(wb, "CR_Log"), p);
        writeBaseline(TemplateReader.sheet(wb, "Baseline"), p);
        writeWeekly(TemplateReader.sheet(wb, "Weekly"), p);
        writeForecast(TemplateReader.sheet(wb, "Forecast"), p);
        wb.setForceFormulaRecalculation(true);
    }

    // ---- cell writing that keeps the cell's existing style ----
    static Cell cell(Sheet s, int row, int col) {
        Row r = s.getRow(row);
        if (r == null) r = s.createRow(row);
        Cell c = r.getCell(col);
        if (c == null) {
            c = r.createCell(col);
            CellStyle st = s.getColumnStyle(col);
            if (r.getRowStyle() != null) st = r.getRowStyle();
            if (st != null) c.setCellStyle(st);
        }
        return c;
    }
    static void put(Sheet s, int row, int col, Object v) {
        Cell c = cell(s, row, col);
        if (c.getCellType() == CellType.FORMULA)
            throw new IllegalStateException(s.getSheetName() + "!" + new CellReference(row, col).formatAsString() + " holds a formula; it is not an input cell.");
        dropInlineString(c);
        if (v == null || (v instanceof String && ((String) v).isEmpty())) c.setBlank();
        else if (v instanceof Number) c.setCellValue(((Number) v).doubleValue());
        else if (v instanceof Boolean) c.setCellValue((Boolean) v);
        else c.setCellValue(v.toString());
    }
    /**
     * Files last saved by a script or LibreOffice keep text inside the cell as an inline string
     * ({@code <c t="inlineStr"><is>..</is></c>}). POI's setters write a new value beside that element without
     * removing it, and Excel and POI keep reading the old inline text, so the edit is lost. Clearing the
     * inline string first turns the cell into an ordinary blank cell; the new text then goes to the
     * shared-strings table as it does for Excel-saved files.
     */
    static void dropInlineString(Cell c) {
        if (!(c instanceof XSSFCell)) return;
        CTCell ct = ((XSSFCell) c).getCTCell();
        if (ct.isSetIs() || (ct.isSetT() && ct.getT() == STCellType.INLINE_STR)) {
            if (ct.isSetIs()) ct.unsetIs();
            if (ct.isSetV()) ct.unsetV();
            if (ct.isSetT()) ct.unsetT();
        }
    }
    static void put(Sheet s, String addr, Object v) {
        CellReference r = new CellReference(addr);
        put(s, r.getRow(), r.getCol(), v);
    }
    static void periodRow(Sheet s, int row, Object[] values) {
        for (int k = 1; k <= Project.PERIODS; k++) put(s, row, C0 + k - 1, values[k]);
    }

    // ---- sheets ----
    static void writeSetup(Sheet s, Project p) {
        put(s, "B7", p.contractType); put(s, "B8", p.contractNo); put(s, "B9", p.customer); put(s, "B10", p.description);
        put(s, "B11", p.popStart); put(s, "B12", p.popEnd); put(s, "B13", p.incrementallyFunded);
        put(s, "B14", p.ffpPrice); put(s, "B15", p.estCost); put(s, "B16", p.fixedFee); put(s, "B17", p.ceiling);
        put(s, "B18", p.loeHours); put(s, "B19", p.ffpRevenueMethod);
        put(s, "B21", p.program); put(s, "B22", p.projectManager); put(s, "B23", p.projectStatus);
        put(s, "B24", p.defaultRate); put(s, "B25", p.baselineApproved);
        put(s, "B27", p.hoursBasis); put(s, "B28", p.costBasis); put(s, "B29", p.unitsBasis);
        put(s, "B31", p.frequency); put(s, "B32", p.weekEndingDay); put(s, "B33", p.firstEndOverride);
        put(s, "B35", p.notifyThreshold); put(s, "B36", p.lookAheadDays); put(s, "B37", p.burnLookbackDays);
        put(s, "B38", p.includeFeeInFundsTest); put(s, "B39", p.underrunTrigger);
        put(s, "B41", p.viewAsOfPeriod); put(s, "B42", p.checkCostJump); put(s, "B43", p.checkStaleWindow);
        for (int i = 0; i < Project.COST_TYPES; i++) { put(s, 45 + i, 1, p.costTypeName[i]); put(s, 45 + i, 2, p.costTypeFee[i]); }
        put(s, "B55", p.reserveFactor); put(s, "B56", p.fiscalYearStartMonth);
        for (int i = 0; i < Project.RESERVE_YEARS; i++) put(s, 57 + i, 1, p.escalation[i]);
        put(s, "B85", p.reserveOnOdc); put(s, "B86", p.reserveOnCommitments); put(s, "B87", p.reserveOnFee);
    }

    static void writeClins(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_CLINS; i++) {
            Clin c = i < p.clins.size() ? p.clins.get(i) : new Clin();
            int r = 4 + i;
            put(s, r, 0, c.clin); put(s, r, 1, c.description); put(s, r, 2, c.scope); put(s, r, 3, c.ffpPrice);
            put(s, r, 4, c.estCost); put(s, r, 5, c.fixedFee); put(s, r, 6, c.ceiling); put(s, r, 7, c.loeHours);
        }
    }

    static void writeLines(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            Line l = p.lines.get(i);
            int r = 5 + i;
            put(s, r, 1, l.code); put(s, r, 2, l.description); put(s, r, 3, l.clin); put(s, r, 4, l.costType);
            put(s, r, 5, l.earnedBy); put(s, r, 6, l.totalUnits); put(s, r, 7, l.baselineStart); put(s, r, 8, l.baselineFinish);
            put(s, r, 9, l.initialHours); put(s, r, 10, l.initialBudget); put(s, r, 11, l.growthHours); put(s, r, 12, l.growthBudget);
            put(s, r, 15, l.feeOverride); put(s, r, 17, l.notes);
        }
    }

    static void writeMod(Sheet s, int r, int c0, Mod m) {
        put(s, r, c0, m.date); put(s, r, c0 + 1, m.ref); put(s, r, c0 + 2, m.type); put(s, r, c0 + 3, m.clin);
        put(s, r, c0 + 4, m.amount); put(s, r, c0 + 5, m.crNo); put(s, r, c0 + 6, m.notes);
    }
    static void writeMods(Sheet s, Project p) {
        if (p.mods.size() > Project.MAX_MODS) throw new IllegalStateException("The workbook holds " + Project.MAX_MODS + " mods; this project has " + p.mods.size() + ".");
        for (int i = 0; i < Project.MAX_MODS; i++) writeMod(s, 4 + i, 0, i < p.mods.size() ? p.mods.get(i) : new Mod());
        for (int i = 0; i < 10; i++) writeMod(s, 4 + i, 9, i < p.parkedMods.size() ? p.parkedMods.get(i) : new Mod());
    }

    static void writeCrs(Sheet s, Project p) {
        if (p.crs.size() > Project.MAX_CRS) throw new IllegalStateException("The workbook holds " + Project.MAX_CRS + " CRs; this project has " + p.crs.size() + ".");
        for (int i = 0; i < Project.MAX_CRS; i++) {
            ConditionReport c = i < p.crs.size() ? p.crs.get(i) : new ConditionReport();
            int r = 5 + i;
            Object[] v = {c.crNo, c.identified, c.unit, c.clin, c.code, c.description, c.tag, c.estimate, c.status, c.rccNo,
                    c.submitted, c.modNo, c.approvedAmount, c.approved, c.rejected, c.notes};
            for (int j = 0; j < v.length; j++) put(s, r, j, v[j]);
        }
    }

    static void writeBaseline(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) periodRow(s, 7 + i, p.lines.get(i).baseline);
    }

    static void writeWeekly(Sheet s, Project p) {
        periodRow(s, 7, p.closeWeek);
        periodRow(s, 8, p.preliminary);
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
        periodRow(s, 270, p.topRisk);
        periodRow(s, 271, p.nextMilestone);
        periodRow(s, 272, p.nextMilestoneDate);
        periodRow(s, 273, p.commentary);
    }

    static void writeForecast(Sheet s, Project p) {
        for (int i = 0; i < Project.MAX_LINES; i++) {
            Line l = p.lines.get(i);
            int r = 7 + i;
            put(s, r, 4, l.rateOverride);
            put(s, r, 5, l.typedEtc);
            periodRow(s, r, l.toGo);
        }
    }
}
