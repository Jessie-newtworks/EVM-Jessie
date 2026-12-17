package org.evmtracker.calc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Values keyed by the workbook cell they reproduce (for example "B33" on Detail), so every number the
 * engine produces can be traced to, and tested against, the same cell in the spreadsheet.
 * A value is a {@link Double}, a {@link String} ("" for an empty-text result) or a {@link Boolean}.
 */
public class Grid {
    public final String sheet;
    private final Map<String, Object> cells = new LinkedHashMap<String, Object>();

    public Grid(String sheet) { this.sheet = sheet; }

    public void set(String addr, Object v) {
        if (v instanceof Integer) v = ((Integer) v).doubleValue();
        else if (v instanceof Long) v = ((Long) v).doubleValue();
        cells.put(addr, v);
    }
    public Object get(String addr) { return cells.get(addr); }
    /** N(cell): numbers as is, anything else 0. */
    public double n(String addr) { Object v = cells.get(addr); return v instanceof Double ? (Double) v : 0; }
    /** The cell as a number; text such as "n/a" is an error in the workbook, so this throws. */
    public double num(String addr) {
        Object v = cells.get(addr);
        if (v instanceof Double) return (Double) v;
        if (v == null || "".equals(v)) return 0;
        throw new IllegalStateException(sheet + "!" + addr + " is not a number: " + v);
    }
    public boolean isNum(String addr) { return cells.get(addr) instanceof Double; }
    public String text(String addr) { Object v = cells.get(addr); return v == null ? "" : v.toString(); }
    public Map<String, Object> all() { return cells; }
}
