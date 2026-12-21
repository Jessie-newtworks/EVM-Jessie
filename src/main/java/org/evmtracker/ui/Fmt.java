package org.evmtracker.ui;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.evmtracker.calc.Xl;

import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Display formats and the parsing of what people type. */
public final class Fmt {
    private Fmt() {}
    /** One per thread: DataFormatter is not thread-safe, and the Portfolio works out several files at once. */
    private static final ThreadLocal<DataFormatter> DF = ThreadLocal.withInitial(DataFormatter::new);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("M/d/yyyy");
    private static final String[] DATE_IN = {"M/d/yyyy", "M/d/yy", "yyyy-MM-dd", "M-d-yyyy", "d MMM yyyy", "MMM d, yyyy"};

    /** Formats a number with an Excel number format string, as the workbook shows it. */
    public static String excel(double v, String fmt) {
        if (fmt == null || fmt.isEmpty() || "General".equals(fmt)) return general(v);
        try { return DF.get().formatRawCellContents(v, 164, fmt); } catch (RuntimeException e) { return general(v); }
    }
    public static String general(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.valueOf((long) v);
        return new DecimalFormat("#,##0.####").format(v);
    }
    public static String money(double v) { return excel(v, "$#,##0;($#,##0);\"-\""); }
    public static String money2(double v) { return excel(v, "$#,##0.00"); }
    public static String num(double v) { return excel(v, "#,##0.0;(#,##0.0);\"-\""); }
    public static String pct(double v) { return excel(v, "0.0%"); }
    public static String idx(double v) { return excel(v, "0.00"); }
    public static String date(double serial) { return serial <= 0 ? "" : Xl.toDate(serial).format(DATE); }
    public static String date(Double serial) { return serial == null ? "" : date(serial.doubleValue()); }

    /** Parses a typed number: commas, $, and a trailing % (divided by 100) are accepted. Blank = null. */
    public static Double parseNumber(String s) {
        if (s == null) return null;
        String t = s.trim().replace(",", "").replace("$", "");
        if (t.isEmpty()) return null;
        boolean neg = t.startsWith("(") && t.endsWith(")");
        if (neg) t = t.substring(1, t.length() - 1);
        boolean pct = t.endsWith("%");
        if (pct) t = t.substring(0, t.length() - 1).trim();
        double v = Double.parseDouble(t);
        if (pct) v /= 100;
        return neg ? -v : v;
    }
    /** Parses a percentage: "8%", "8" (read as 8%) or "0.08". */
    public static Double parsePercent(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        if (s.trim().endsWith("%")) return parseNumber(s);
        double v = parseNumber(s);
        return Math.abs(v) > 1 ? v / 100 : v;
    }
    /** Parses a date to an Excel serial. Blank = null. */
    public static Double parseDate(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        String t = s.trim();
        for (String f : DATE_IN) {
            try {
                LocalDate d = LocalDate.parse(t, DateTimeFormatter.ofPattern(f, java.util.Locale.US));
                if (d.getYear() < 100) d = d.plusYears(2000);
                return Xl.serial(d);
            } catch (DateTimeParseException ignored) { }
        }
        throw new IllegalArgumentException("Not a date: " + s + " (type it as m/d/yyyy)");
    }
}
