package org.evmtracker;

import org.evmtracker.io.TemplateReader;
import org.evmtracker.io.TemplateWriter;
import org.evmtracker.model.Project;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.Assert.*;

/**
 * Files saved by a script or LibreOffice keep text as inline strings ({@code t="inlineStr"}) rather than in
 * the shared-strings table. Changing such a cell must replace its text, not leave the old text behind.
 */
public class InlineStringSaveTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void editedTextReplacesInlineString() throws Exception {
        File work = tmp.newFile("work.xlsx");
        Files.copy(new File("samples/raw_FFP.xlsx").toPath(), work.toPath(), StandardCopyOption.REPLACE_EXISTING);
        String setupXml = sheetXml(work, "Setup");
        assertTrue("sample should hold B8 as an inline string", setupXml.contains("<c r=\"B8\"") && setupXml.contains("N00024-26-F-0001"));

        Project p = TemplateReader.read(work);
        assertEquals("N00024-26-F-0001", p.contractNo);
        p.contractNo = "N00024-27-F-0099";
        p.description = "Renamed in the app";
        p.customer = null; // clearing a text cell
        p.lines.get(0).description = "Line renamed";
        TemplateWriter.save(p, work, null);

        Project back = TemplateReader.read(work);
        assertEquals("N00024-27-F-0099", back.contractNo);
        assertEquals("Renamed in the app", back.description);
        assertTrue(back.customer == null || back.customer.isEmpty());
        assertEquals("Line renamed", back.lines.get(0).description);

        String xml = sheetXml(work, "Setup");
        assertFalse("old contract number left in the file", xml.contains("N00024-26-F-0001"));
        assertFalse("old customer left in the file", xml.contains("NAVSEA"));
    }

    /** The raw XML of a worksheet, found by name through workbook.xml and its relationships. */
    static String sheetXml(File xlsx, String name) throws Exception {
        try (ZipFile z = new ZipFile(xlsx)) {
            String wb = read(z, "xl/workbook.xml");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<(?:\\w+:)?sheet [^>]*name=\"" + name + "\"[^>]*r:id=\"([^\"]+)\"").matcher(wb);
            assertTrue(m.find());
            String rels = read(z, "xl/_rels/workbook.xml.rels");
            java.util.regex.Matcher t = java.util.regex.Pattern.compile("<Relationship [^>]*Id=\"" + m.group(1) + "\"[^>]*Target=\"([^\"]+)\"|<Relationship [^>]*Target=\"([^\"]+)\"[^>]*Id=\"" + m.group(1) + "\"").matcher(rels);
            assertTrue(t.find());
            String target = t.group(1) != null ? t.group(1) : t.group(2);
            target = target.startsWith("/") ? target.substring(1) : "xl/" + target;
            return read(z, target);
        }
    }
    static String read(ZipFile z, String entry) throws Exception {
        ZipEntry e = z.getEntry(entry);
        assertNotNull(entry, e);
        try (InputStream in = z.getInputStream(e)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
