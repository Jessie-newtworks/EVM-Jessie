package org.evmtracker;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.model.Project;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCell;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The fast streaming reader gives exactly the same project as loading the whole workbook with POI. */
public class StreamingReadTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void streamedReadMatchesFullWorkbookRead() throws Exception {
        List<File> files = new ArrayList<>();
        for (String dir : new String[]{"src/test/resources/golden", "samples"}) {
            File[] fs = new File(dir).listFiles();
            if (fs != null) for (File f : fs) if (f.getName().endsWith(".xlsx")) files.add(f);
        }
        assertTrue("no test workbooks found", files.size() > 5);
        for (File f : files) {
            Project fast = TemplateReader.read(f);
            Project full;
            try (Workbook wb = WorkbookFactory.create(f, null, true)) { full = TemplateReader.read(wb); }
            List<String> diffs = new ArrayList<>();
            compare("project", fast, full, diffs);
            assertEquals(f.getName() + " differs: " + diffs, 0, diffs.size());
        }
    }

    /**
     * App version 0.2.0 saved text into inline-string cells without removing the inline text, leaving
     * {@code <c t="inlineStr"><v>FFP</v><is><t>FFP</t></is></c>}. The text must be read once, not twice, and
     * where the two differ the inline text counts, as it does in Excel.
     */
    @Test
    public void inlineTextWithLeftoverValueIsReadOnce() throws Exception {
        for (String name : new String[]{"raw_FFP.xlsx", "raw_TM.xlsx", "raw_CPFF-LOE.xlsx", "raw_CPFF-Completion.xlsx"}) {
            File sample = new File("samples", name);
            File old = tmp.newFile("v020_" + name);
            int both = 0;
            try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(sample)); OutputStream out = new FileOutputStream(old)) {
                for (String sheet : new String[]{"Setup", "CLINs", "Lines", "Mods", "CR_Log", "Weekly"}) {
                    for (Row row : wb.getSheet(sheet)) for (Cell c : row) {
                        CTCell ct = ((XSSFCell) c).getCTCell();
                        if (ct.getT() != STCellType.INLINE_STR || !ct.isSetIs()) continue;
                        ct.setV(c.getStringCellValue()); // what 0.2.0 left behind
                        both++;
                    }
                }
                ((XSSFCell) wb.getSheet("Setup").getRow(7).getCell(1)).getCTCell().setV("EDITED-IN-0.2.0");
                wb.write(out);
            }
            assertTrue(name + " should have inline strings", both > 10);
            assertTrue(InlineStringSaveTest.sheetXml(old, "Setup").contains("<v>EDITED-IN-0.2.0</v><is>"));

            List<String> diffs = new ArrayList<>();
            compare("project", TemplateReader.read(old), TemplateReader.read(sample), diffs);
            assertEquals(name + " differs: " + diffs, 0, diffs.size());
        }
    }

    /** Compares public fields recursively: model objects, lists and arrays. */
    static void compare(String path, Object a, Object b, List<String> diffs) throws IllegalAccessException {
        if (a == null || b == null) { if (a != b) diffs.add(path + ": " + a + " vs " + b); return; }
        if (a instanceof Collection) {
            List<?> la = new ArrayList<>((Collection<?>) a), lb = new ArrayList<>((Collection<?>) b);
            if (la.size() != lb.size()) { diffs.add(path + ".size: " + la.size() + " vs " + lb.size()); return; }
            for (int i = 0; i < la.size(); i++) compare(path + "[" + i + "]", la.get(i), lb.get(i), diffs);
            return;
        }
        if (a.getClass().isArray()) {
            int n = Array.getLength(a);
            for (int i = 0; i < n; i++) compare(path + "[" + i + "]", Array.get(a, i), Array.get(b, i), diffs);
            return;
        }
        if (a.getClass().getName().startsWith("org.evmtracker.model.")) {
            for (Field f : a.getClass().getFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                compare(path + "." + f.getName(), f.get(a), f.get(b), diffs);
            }
            return;
        }
        if (!a.equals(b)) diffs.add(path + ": " + a + " vs " + b);
    }
}
