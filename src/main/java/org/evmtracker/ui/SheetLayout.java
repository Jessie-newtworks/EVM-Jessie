package org.evmtracker.ui;

import org.apache.poi.ss.util.CellReference;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Static text, number formats and column widths of a workbook sheet, extracted from the v7.2 template. */
public class SheetLayout {
    public static class Cell {
        public boolean formula, bold;
        public String fmt, text;
    }
    public final String sheet;
    public final Map<String, Cell> cells = new HashMap<String, Cell>();
    public int maxRow, maxCol;
    public final Map<Integer, Double> widths = new HashMap<Integer, Double>();

    public SheetLayout(String sheet) {
        this.sheet = sheet;
        try {
            read("/layout/" + sheet + ".tsv", true);
            read("/layout/" + sheet + ".cols", false);
        } catch (IOException e) {
            throw new IllegalStateException("Missing layout for " + sheet, e);
        }
    }

    private void read(String res, boolean tsv) throws IOException {
        InputStream in = SheetLayout.class.getResourceAsStream(res);
        if (in == null) throw new IOException(res);
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        try {
            String line;
            int col = 0;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.isEmpty()) continue;
                String[] f = line.split("\t", -1);
                if (!tsv) { widths.put(col++, Double.valueOf(f[1])); continue; }
                Cell c = new Cell();
                c.formula = "F".equals(f[1]);
                c.bold = "1".equals(f[2]);
                c.fmt = f[3];
                c.text = f[4];
                cells.put(f[0], c);
                CellReference ref = new CellReference(f[0]);
                maxRow = Math.max(maxRow, ref.getRow());
                maxCol = Math.max(maxCol, ref.getCol());
            }
        } finally {
            r.close();
        }
    }
}
