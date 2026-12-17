package org.evmtracker.tools;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Developer tool. Fills a copy of the v7.2 template with made-up sample data (input cells only) for the golden tests.
 * The formulas' saved results are removed, so the next spreadsheet program to open the file works them all out.
 * <pre>
 * mvn -q test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.evmtracker.tools.MakeSample \
 *     -Dexec.args="TEMPLATE.xlsx OUT.xlsx CTYPE [basis] [options...]"
 * </pre>
 * CTYPE is FFP, CPFF-Completion, CPFF-LOE or T&amp;M; basis is "To date" (default) or "This week".
 * Options: asof monthly biweekly nofee output nores noodc lof nopm.
 */
public final class MakeSample {
    private MakeSample() {}

    private static final Object NONE = new Object();   // clears a cell
    private static LocalDate d(int y, int m, int day) { return LocalDate.of(y, m, day); }
    private static String col(int oneBased) { return CellReference.convertNumToColString(oneBased - 1); }

    public static void main(String[] a) throws Exception {
        if (a.length < 3) { System.err.println("usage: MakeSample TEMPLATE OUT CTYPE [basis] [options...]"); System.exit(2); }
        String basis = a.length > 3 ? a[3] : "To date";
        Set<String> opts = new HashSet<String>(Arrays.asList(a).subList(Math.min(4, a.length), a.length));
        make(new File(a[0]), new File(a[1]), a[2], basis, opts);
    }

    public static void make(File template, File out, String ctype, String basis, Set<String> opts) throws Exception {
        Random rnd = new Random((ctype + basis).hashCode() & 0xffff);
        XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(template));
        try {
            Sheet S = wb.getSheet("Setup"), C = wb.getSheet("CLINs"), Ln = wb.getSheet("Lines"), M = wb.getSheet("Mods"), CR = wb.getSheet("CR_Log"),
                    B = wb.getSheet("Baseline"), W = wb.getSheet("Weekly"), F = wb.getSheet("Forecast");
            boolean cp = ctype.startsWith("CPFF"), week = "This week".equals(basis);

            set(S, "B7", ctype); set(S, "B8", "N00024-26-F-0001"); set(S, "B9", "NAVSEA"); set(S, "B10", "Sample " + ctype);
            set(S, "B11", d(2026, 7, 6)); set(S, "B12", d(2027, 9, 30));
            if (ctype.equals("FFP")) set(S, "B14", 1500000);
            if (cp) { set(S, "B13", "Y"); set(S, "B15", 1300000); set(S, "B16", 104000); }
            if (ctype.equals("T&M")) { set(S, "B13", "Y"); set(S, "B17", 1600000); }
            if (ctype.equals("CPFF-LOE")) set(S, "B18", 12000);
            set(S, "B19", "Cost-to-cost");
            set(S, "B24", 95);
            set(S, "B27", basis); set(S, "B28", basis); set(S, "B29", basis);
            set(S, "B31", "Weekly"); set(S, "B32", "Friday");
            set(S, "B37", 60);
            Object[][] types = {{"Labor", 0.08}, {"Services", 0.04}, {"Materials", null}, {"Travel", null}, {"Other", 0.02}};
            for (int i = 0; i < types.length; i++) {
                set(S, "B" + (46 + i), types[i][0]);
                if (types[i][1] != null) set(S, "C" + (46 + i), types[i][1]);
            }
            set(S, "B55", 0.05); set(S, "B56", "October");
            double[] esc = {1.0, 1.03, 1.06};
            for (int i = 0; i < esc.length; i++) set(S, "B" + (58 + i), esc[i]);

            set(C, "A5", "0001"); set(C, "B5", "Valve overhaul"); set(C, "A6", "0002"); set(C, "B6", "Engineering support");
            if (ctype.equals("FFP")) { set(C, "D5", 1000000); set(C, "D6", 500000); }
            if (cp) { set(C, "E5", 900000); set(C, "E6", 400000); set(C, "F5", 72000); set(C, "F6", 32000); }
            if (ctype.equals("T&M")) { set(C, "G5", 1000000); set(C, "G6", 600000); }

            // code, desc, clin, type, earned, units, start, finish, initial hrs, initial $, growth hrs, growth $, fee override, notes
            Object[][] lines = {
                    {"1234.0001.001L", "Valve overhaul labor", "0001", "Labor", "Units", 24, d(2026, 7, 10), d(2027, 3, 31), 4000, 380000, 400, 38000, null, ""},
                    {"1234.0001.002L", "Engineering labor", "0002", "Labor", "Percent", null, null, null, 3000, 300000, 0, 0, null, ""},
                    {"1234.0001.003L", "PM support", "0002", "Labor", "Level of effort", null, d(2026, 7, 6), d(2027, 9, 30), 1500, 135000, 0, 0, 0.06, ""},
                    {"1234.0001.004M", "Valve parts", "0001", "Materials", "Percent", null, d(2026, 8, 1), d(2027, 2, 28), 0, 220000, 0, 15000, null, ""},
                    {"1234.0001.005T", "Travel", "0002", "Travel", "Level of effort", null, null, null, 0, 40000, 0, 0, null, ""},
                    {"1234.0001.006S", "NDT services", "0001", "Services", "Units", 12, d(2026, 9, 1), d(2027, 5, 31), 0, 90000, 0, 0, null, ""},
                    {"1234.0001.001L", "Valve overhaul labor - CLIN 2 share", "0002", "Labor", "Units", 10, d(2026, 10, 1), d(2027, 6, 30), 800, 76000, 0, 0, null, ""},
                    {"RISK-01", "Worst case: bodies fail NDT", "0001", "Labor", "Risk", null, null, null, null, null, null, null, null, "6 bodies x $9,500"},
            };
            String lineCols = "BCDEFGHIJKLMPR";
            for (int i = 0; i < lines.length; i++)
                for (int k = 0; k < lineCols.length(); k++) {
                    Object v = lines[i][k];
                    if (v != null && !"".equals(v)) set(Ln, lineCols.charAt(k) + "" + (6 + i), v);
                }

            Object[][] mods = {
                    {d(2026, 7, 6), "P00000", "Funding allotment", "0001", 600000},
                    {d(2026, 7, 6), "P00000", "Funding allotment", "0002", 300000},
                    {d(2026, 10, 15), "P00001", "Est cost / ceiling / price increase", "0001", 53000},
                    {d(2026, 12, 1), "P00002", "Funding allotment", "0001", 250000},
                    {d(2026, 10, 15), "P00001", "Fee increase", "0001", 4240},
                    {d(2026, 11, 20), "P00003", "Est cost increase (no fee)", "0002", 20000},
                    {d(2027, 3, 1), "P00004", "LOE hours increase", "0002", 500},
            };
            int nMods = cp ? 7 : 4;
            for (int i = 0; i < nMods; i++) {
                for (int k = 0; k < 5; k++) set(M, "ABCDE".charAt(k) + "" + (5 + i), mods[i][k]);
                set(M, "F" + (5 + i), i == 2 ? "CR-001" : NONE);
            }

            Object[][] crs = {
                    {"CR-001", d(2026, 8, 20), "Hull 1", "0001", "1234.0001.001L", "Corroded bodies", "Cost impact", 55000, "Approved", "RCC-1", d(2026, 9, 1), "P00001", 53000, d(2026, 10, 15), null},
                    {"CR-002", d(2026, 10, 5), "Hull 2", "0001", "1234.0001.004M", "Extra seals", "Cost impact", 12000, "Submitted", "RCC-2", d(2026, 10, 20), null, null, null, null},
                    {"CR-003", d(2026, 11, 1), "Hull 2", "0002", "1234.0001.002L", "Drawing update", "Cost impact (no fee)", 8000, "Identified", null, null, null, null, null, null},
                    {"CR-004", d(2026, 11, 10), "Hull 1", "0001", "1234.0001.006S", "Rejected NDT", "Cost impact", 5000, "Rejected", "RCC-3", d(2026, 11, 15), null, null, null, d(2026, 12, 1)},
                    {"CR-005", d(2026, 11, 12), "Hull 1", "0001", "1234.0001.001L", "Info", "Info only", null, "Closed - info only", null, null, null, null, null, null},
            };
            for (int i = 0; i < crs.length; i++)
                for (int k = 0; k < 15; k++) if (crs[i][k] != null) set(CR, "ABCDEFGHIJKLMNO".charAt(k) + "" + (6 + i), crs[i][k]);

            // Baseline typed for line 1 (hours) and line 4 ($)
            for (int w = 2; w <= 38; w++) set(B, col(9 + w) + "8", round(4400.0 / 37, 1));
            for (int w = 5; w <= 34; w++) set(B, col(9 + w) + "11", (double) Math.round(235000.0 / 30));

            // Weekly: 24 weeks of actuals
            final int NW = 24;
            double[] cum = new double[7], cumc = new double[7], prog = new double[7];
            Integer[] rates = {98, 102, 90, null, null, null, 96};
            for (int w = 1; w <= NW; w++) {
                String c = col(9 + w);
                if (w % 4 == 0) set(W, c + "8", "Y");
                if (w == NW) set(W, c + "9", "Y");
                for (int i = 0; i < 7; i++) {
                    if (w == 7 && i == 1) continue;   // a blank week
                    double hrs = rates[i] == null ? 0 : uniform(rnd, 60, 140) * (i == 2 || i == 6 ? 0.5 : 1);
                    double cost = rates[i] != null ? hrs * rates[i] : uniform(rnd, 2000, 9000);
                    cum[i] += hrs; cumc[i] += cost;
                    if (rates[i] != null) set(W, c + (11 + i), round(week ? hrs : cum[i], 1));
                    set(W, c + (96 + i), round(week ? cost : cumc[i], 2));
                    if (i == 0 || i == 5 || i == 6) {
                        int tot = (Integer) lines[i][5];
                        if (w % 3 == 0) {
                            prog[i] = Math.min(tot, prog[i] + 1);
                            set(W, c + (187 + i), week ? 1.0 : prog[i]);
                        }
                    } else if (i == 1 || i == 3) {
                        prog[i] = Math.min(1.0, prog[i] + uniform(rnd, 0.01, 0.05));
                        set(W, c + (187 + i), round(prog[i], 3));
                    }
                }
                if (w % 2 == 0) set(W, c + "181", round(uniform(rnd, 20000, 60000), 2));
                if (w == 8 || w == 20) set(W, c + "182", w == 8 ? 1450000 : 1520000);
                if (ctype.equals("T&M")) set(W, c + "183", round((cumc[0] + cumc[1] + cumc[2] + cumc[6]) * 1.1, 2));
            }
            set(W, col(9 + 20) + "270", d(2027, 10, 15)); set(W, col(9 + 20) + "271", "Supplier late on bodies");
            set(W, col(9 + 22) + "272", "Hull 2 delivery"); set(W, col(9 + 22) + "273", d(2027, 4, 30)); set(W, col(9 + 23) + "274", "Tracking to plan");

            // Forecast
            for (int w = NW + 1; w < NW + 30; w++) set(F, col(9 + w) + "8", 110);   // line 1 weekly plan (hours)
            set(F, "F9", 150000);                                                   // line 2 typed ETC
            for (int w = NW - 2; w < NW + 20; w++) set(F, col(9 + w) + "11", 3000); // line 4 weekly plan $ (before the data date: ignored)
            set(F, "E8", 101);
            set(F, "F15", 57000);                                                   // risk amount

            if (opts.contains("asof")) set(S, "B41", 15);
            if (opts.contains("monthly")) set(S, "B31", "Monthly");
            if (opts.contains("biweekly")) { set(S, "B31", "Biweekly"); set(S, "B32", "Wednesday"); }
            if (opts.contains("nofee")) {
                for (int i = 0; i < 8; i++) set(S, "C" + (46 + i), NONE);
                for (int r = 6; r < 46; r++) set(Ln, "P" + r, NONE);
            }
            if (opts.contains("output")) set(S, "B19", "Output");
            if (opts.contains("nores")) set(S, "B55", NONE);
            if (opts.contains("noodc")) { set(S, "B85", "N"); set(S, "B86", "N"); set(S, "B87", "N"); }
            if (opts.contains("lof")) set(S, "B13", "N");
            if (opts.contains("nopm"))
                for (int r = 270; r < 275; r++) for (int w = 1; w < 60; w++) set(W, col(9 + w) + r, NONE);

            dropSavedResults(wb);
            OutputStream os = new FileOutputStream(out);
            try { wb.write(os); } finally { os.close(); }
        } finally {
            wb.close();
        }
    }

    /**
     * Removes every formula's saved result and asks for a full recalculation on open, so LibreOffice or Excel
     * works out the whole workbook from the new inputs (LibreOffice otherwise keeps the template's saved results).
     */
    static void dropSavedResults(XSSFWorkbook wb) {
        for (Sheet sh : wb)
            for (Row row : sh)
                for (Cell c : row)
                    if (c.getCellType() == CellType.FORMULA) {
                        XSSFCell x = (XSSFCell) c;
                        if (x.getCTCell().isSetV()) x.getCTCell().unsetV();
                        if (x.getCTCell().isSetT()) x.getCTCell().unsetT();
                    }
        wb.setForceFormulaRecalculation(true);
    }

    private static double uniform(Random r, double a, double b) { return a + (b - a) * r.nextDouble(); }
    private static double round(double v, int places) { double f = Math.pow(10, places); return Math.round(v * f) / f; }

    private static void set(Sheet sh, String addr, Object v) {
        CellReference ref = new CellReference(addr);
        Row row = sh.getRow(ref.getRow());
        if (row == null) { if (v == NONE) return; row = sh.createRow(ref.getRow()); }
        Cell c = row.getCell(ref.getCol());
        if (c == null) { if (v == NONE) return; c = row.createCell(ref.getCol()); }
        if (v == NONE) c.setBlank();
        else if (v instanceof String) c.setCellValue((String) v);
        else if (v instanceof Number) c.setCellValue(((Number) v).doubleValue());
        else if (v instanceof LocalDate) c.setCellValue((LocalDate) v);
        else throw new IllegalArgumentException(addr + ": " + v);
    }
}
