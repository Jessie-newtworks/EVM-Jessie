package org.evmtracker;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellReference;
import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Grid;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.model.Project;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertTrue;

/**
 * Golden tests: sample workbooks filled from the v7.2 template and recalculated by LibreOffice are the
 * reference. The engine reads their inputs and must reproduce every Detail and Checks cell it computes.
 */
@RunWith(Parameterized.class)
public class GoldenTest {
    @Parameterized.Parameters(name = "{0}")
    public static Collection<Object[]> files() {
        List<Object[]> out = new ArrayList<Object[]>();
        File[] fs = new File(System.getProperty("golden.dir", "src/test/resources/golden")).listFiles();
        if (fs != null) for (File f : fs) if (f.getName().endsWith(".xlsx")) out.add(new Object[]{f.getName()});
        return out;
    }

    private final String name;
    public GoldenTest(String name) { this.name = name; }

    @Test
    public void engineMatchesWorkbook() throws Exception {
        File file = new File(System.getProperty("golden.dir", "src/test/resources/golden"), name);
        Workbook wb = WorkbookFactory.create(file, null, true);
        try {
            Project p = TemplateReader.read(wb);
            Engine e = Engine.run(p);
            List<String> diffs = new ArrayList<String>();
            int compared = compare(wb.getSheet("Detail"), e.detail.g, diffs);
            compared += compare(wb.getSheet("Checks"), e.checks.g, diffs);
            compared += compare(wb.getSheet("Lines"), org.evmtracker.calc.SheetViews.lines(e), diffs);
            compared += compare(wb.getSheet("Baseline"), org.evmtracker.calc.SheetViews.baseline(e), diffs);
            compared += compare(wb.getSheet("Forecast"), org.evmtracker.calc.SheetViews.forecast(e), diffs);
            compared += compare(wb.getSheet("Timeline"), org.evmtracker.calc.SheetViews.timeline(e), diffs);
            compared += compare(wb.getSheet("Setup"), org.evmtracker.calc.SheetViews.setup(e), diffs);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(80, diffs.size()); i++) sb.append("\n  ").append(diffs.get(i));
            System.out.println(name + ": compared " + compared + " cells, " + diffs.size() + " differ" + sb);
            assertTrue(name + ": " + diffs.size() + " cells differ" + sb, diffs.isEmpty());
        } finally {
            wb.close();
        }
    }

    static int compare(Sheet s, Grid g, List<String> diffs) {
        int n = 0;
        for (Map.Entry<String, Object> en : g.all().entrySet()) {
            CellReference ref = new CellReference(en.getKey());
            Row row = s.getRow(ref.getRow());
            Cell c = row == null ? null : row.getCell(ref.getCol());
            Object want = value(c), got = en.getValue();
            n++;
            if (!same(want, got)) diffs.add(s.getSheetName() + "!" + en.getKey() + " workbook=" + want + " engine=" + got);
        }
        return n;
    }

    static Object value(Cell c) {
        if (c == null) return "";
        CellType t = c.getCellType();
        if (t == CellType.FORMULA) t = c.getCachedFormulaResultType();
        switch (t) {
            case NUMERIC: return c.getNumericCellValue();
            case STRING: return c.getStringCellValue();
            case BOOLEAN: return c.getBooleanCellValue();
            case ERROR: return "#ERR" + c.getErrorCellValue();
            default: return "";
        }
    }

    static boolean same(Object want, Object got) {
        if (got == null) got = "";
        if (want instanceof Double && got instanceof Double) {
            double a = (Double) want, b = (Double) got;
            return Math.abs(a - b) <= 1e-6 + 1e-9 * Math.max(Math.abs(a), Math.abs(b));
        }
        if (want instanceof Boolean && got instanceof Double) return ((Boolean) want ? 1.0 : 0.0) == (Double) got;
        return want.toString().equals(got.toString());
    }
}
