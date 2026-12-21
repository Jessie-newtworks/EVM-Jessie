package org.evmtracker;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.model.Project;
import org.junit.Test;

import java.io.File;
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
