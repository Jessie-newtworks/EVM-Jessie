package org.evmtracker.io;

import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.eventusermodel.ReadOnlySharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Reads the cell values of chosen sheets straight from the .xlsx file with a SAX parser, without building
 * POI's in-memory model of the whole workbook. A tracker's calculated sheets (Timeline, ChartData, Detail and
 * the Dashboard) make up most of the file and are skipped unread, and only cells that hold a value are kept.
 * Values follow {@link TemplateReader#value}: the cached result of a formula, null for blanks, empty text and errors.
 */
final class StreamingSheets {
    private StreamingSheets() {}

    static Map<String, TemplateReader.Cells> read(File file, String... names) throws IOException {
        Set<String> wanted = new HashSet<>(Arrays.asList(names));
        Map<String, TemplateReader.Cells> out = new HashMap<>();
        try (OPCPackage pkg = OPCPackage.open(file, PackageAccess.READ)) {
            XSSFReader xr = new XSSFReader(pkg);
            ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pkg, false);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) xr.getSheetsData();
            while (it.hasNext()) {
                try (InputStream in = it.next()) {
                    String name = it.getSheetName();
                    if (!wanted.contains(name)) continue;
                    Handler h = new Handler(strings);
                    XMLReader parser = XMLHelper.newXMLReader();
                    parser.setContentHandler(h);
                    parser.parse(new InputSource(in));
                    out.put(name, h.sheet);
                }
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Could not read " + file.getName() + ": " + e.getMessage(), e);
        }
        return out;
    }

    /** One sheet's values, by row then column. */
    static final class SparseSheet implements TemplateReader.Cells {
        private final Map<Integer, Map<Integer, Object>> rows = new HashMap<>();
        void put(int row, int col, Object v) { rows.computeIfAbsent(row, r -> new HashMap<>()).put(col, v); }
        @Override public Object value(int row, int col) {
            Map<Integer, Object> r = rows.get(row);
            return r == null ? null : r.get(col);
        }
    }

    /**
     * SAX handler for {@code <sheetData>}: {@code <c r="B7" t="s"><v>3</v></c>}, inline strings in {@code <is><t>}.
     * App version 0.2.0 could leave an inline-string cell holding both a {@code <v>} and its {@code <is>} text.
     * Excel and POI show the {@code <is>} text of such a cell, so it is kept apart from {@code <v>} and wins here too.
     */
    private static final class Handler extends DefaultHandler {
        final SparseSheet sheet = new SparseSheet();
        private final ReadOnlySharedStringsTable strings;
        private final StringBuilder text = new StringBuilder();
        private final StringBuilder inline = new StringBuilder();
        private boolean inValue, inInlineText, hasInline, inPhonetic;
        private String ref, type;
        private int nextCol, row = -1;

        Handler(ReadOnlySharedStringsTable strings) { this.strings = strings; }

        @Override public void startElement(String uri, String local, String qName, Attributes a) {
            String n = local == null || local.isEmpty() ? qName : local;
            switch (n) {
                case "row": {
                    String r = a.getValue("r");
                    row = r != null ? Integer.parseInt(r) - 1 : row + 1;
                    nextCol = 0;
                    break;
                }
                case "c":
                    ref = a.getValue("r");
                    type = a.getValue("t");
                    text.setLength(0);
                    inline.setLength(0);
                    hasInline = false;
                    break;
                case "v":
                    inValue = true;
                    text.setLength(0);
                    break;
                case "is": hasInline = true; break;
                case "rPh": inPhonetic = true; break; // a reading guide, not part of the text
                case "t":
                    if (hasInline && !inPhonetic) inInlineText = true;
                    break;
                default:
            }
        }

        @Override public void characters(char[] ch, int start, int length) {
            if (inValue) text.append(ch, start, length);
            else if (inInlineText) inline.append(ch, start, length);
        }

        @Override public void endElement(String uri, String local, String qName) {
            String n = local == null || local.isEmpty() ? qName : local;
            switch (n) {
                case "v": inValue = false; break;
                case "t": inInlineText = false; break;
                case "rPh": inPhonetic = false; break;
                case "c": {
                    int r = row, c = nextCol;
                    if (ref != null) { CellReference cr = new CellReference(ref); r = cr.getRow(); c = cr.getCol(); }
                    nextCol = c + 1;
                    Object v = convert(type, ("inlineStr".equals(type) && hasInline ? inline : text).toString());
                    if (v != null) sheet.put(r, c, v);
                    break;
                }
                default:
            }
        }

        private Object convert(String t, String raw) {
            if (t == null || "n".equals(t)) {
                if (raw.isEmpty()) return null;
                try { return Double.valueOf(raw); } catch (NumberFormatException e) { return null; }
            }
            switch (t) {
                case "s": {
                    if (raw.isEmpty()) return null;
                    String s = strings.getItemAt(Integer.parseInt(raw.trim())).getString();
                    return s == null || s.isEmpty() ? null : s;
                }
                case "str":
                case "inlineStr":
                    return raw.isEmpty() ? null : raw;
                case "b":
                    return raw.isEmpty() ? null : Boolean.valueOf("1".equals(raw.trim()) || "true".equalsIgnoreCase(raw.trim()));
                default: // "e" (error) and anything else: no value, as POI's reader gives
                    return null;
            }
        }
    }
}
