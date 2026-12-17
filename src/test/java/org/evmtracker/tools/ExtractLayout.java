package org.evmtracker.tools;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCol;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCols;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/**
 * Developer tool. Extracts the static text, number formats and column widths of the Detail and Checks
 * sheets from the v7.2 template into the layout resources the desktop app renders with the engine's values.
 * Run it again only when the template changes:
 * {@code mvn -q test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.evmtracker.tools.ExtractLayout -Dexec.args="TEMPLATE.xlsx src/main/resources/layout"}
 */
public final class ExtractLayout {
    private ExtractLayout() {}

    public static void main(String[] a) throws Exception {
        if (a.length != 2) { System.err.println("usage: ExtractLayout TEMPLATE.xlsx OUTDIR"); System.exit(2); }
        XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(a[0]));
        try {
            extract(wb.getSheet("Detail"), 21, new File(a[1]));
            extract(wb.getSheet("Checks"), 4, new File(a[1]));
        } finally {
            wb.close();
        }
    }

    static void extract(XSSFSheet ws, int maxCol, File outDir) throws Exception {
        PrintWriter f = new PrintWriter(new OutputStreamWriter(new FileOutputStream(new File(outDir, ws.getSheetName() + ".tsv")), StandardCharsets.UTF_8));
        try {
            f.print("#addr\tkind\tbold\tfmt\ttext\n");
            for (int r = 0; r <= ws.getLastRowNum(); r++) {
                Row row = ws.getRow(r);
                if (row == null) continue;
                for (int c = 0; c < maxCol; c++) {
                    XSSFCell cell = (XSSFCell) row.getCell(c);
                    if (cell == null) continue;
                    String addr = new CellReference(r, c).formatAsString(false);
                    String fmt = cell.getCellStyle() == null ? "General" : cell.getCellStyle().getDataFormatString();
                    if (fmt == null || fmt.isEmpty()) fmt = "General";
                    String bold = cell.getCellStyle() != null && cell.getCellStyle().getFont().getBold() ? "1" : "0";
                    CellType t = cell.getCellType();
                    if (t == CellType.BLANK) {
                        if (!"General".equals(fmt)) f.print(addr + "\tE\t" + bold + "\t" + fmt + "\t\n");
                        continue;
                    }
                    boolean formula = t == CellType.FORMULA;
                    String text = formula ? "" : text(cell).replace('\t', ' ').replace('\n', ' ');
                    f.print(addr + "\t" + (formula ? "F" : "T") + "\t" + bold + "\t" + fmt + "\t" + text + "\n");
                }
            }
        } finally {
            f.close();
        }
        // As the app's layout files have always been made: a width set on a range of columns is taken for the
        // range's first column only, and other columns get the default of 10 (the screen widens some itself).
        String[] widths = new String[maxCol];
        java.util.Arrays.fill(widths, "10");
        for (CTCols cols : ws.getCTWorksheet().getColsArray())
            for (CTCol col : cols.getColArray())
                if (col.isSetWidth() && col.getWidth() != 0 && col.getMin() <= maxCol) widths[(int) col.getMin() - 1] = String.valueOf(col.getWidth());
        PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(new File(outDir, ws.getSheetName() + ".cols")), StandardCharsets.UTF_8));
        try {
            for (int i = 0; i < maxCol; i++) w.print(CellReference.convertNumToColString(i) + "\t" + widths[i] + "\n");
        } finally {
            w.close();
        }
    }

    private static String text(Cell c) {
        switch (c.getCellType()) {
            case NUMERIC: return num(c.getNumericCellValue());
            case BOOLEAN: return c.getBooleanCellValue() ? "True" : "False";
            default: return c.getStringCellValue();
        }
    }

    /** Whole numbers without a decimal point, others as Java prints a double. */
    private static String num(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.valueOf(v);
    }
}
