package org.evmtracker.calc;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

/** Small helpers that reproduce the Excel functions the workbook relies on. */
public final class Xl {
    private Xl() {}

    /** Excel 1900 date serial of 1970-01-01. */
    public static final long EPOCH_SERIAL = 25569;

    /** N(): a blank or non-number is 0. */
    public static double n(Double d) { return d == null ? 0 : d; }
    public static double n(Object o) { return o instanceof Number ? ((Number) o).doubleValue() : 0; }

    public static boolean blank(String s) { return s == null || s.isEmpty(); }
    public static boolean blank(Object o) { return o == null || (o instanceof String && ((String) o).isEmpty()); }
    public static String str(String s) { return s == null ? "" : s; }

    public static LocalDate toDate(double serial) { return LocalDate.ofEpochDay((long) Math.floor(serial) - EPOCH_SERIAL); }
    public static double serial(LocalDate d) { return d.toEpochDay() + EPOCH_SERIAL; }

    /** DATE(y, m, d) with Excel's month roll-over. */
    public static double date(int y, int m, int d) {
        YearMonth ym = YearMonth.of(y, 1).plusMonths(m - 1);
        return serial(ym.atDay(1).plusDays(d - 1));
    }
    public static int year(double serial) { return toDate(serial).getYear(); }
    public static int month(double serial) { return toDate(serial).getMonthValue(); }
    /** WEEKDAY(serial): Sunday = 1 ... Saturday = 7. */
    public static int weekday(double serial) {
        DayOfWeek dow = toDate(serial).getDayOfWeek();
        return dow.getValue() % 7 + 1;
    }
    /** EOMONTH(serial, months). */
    public static double eomonth(double serial, int months) {
        YearMonth ym = YearMonth.from(toDate(serial)).plusMonths(months);
        return serial(ym.atEndOfMonth());
    }
    /** Excel MOD: result takes the sign of the divisor. */
    public static double mod(double a, double b) { return a - b * Math.floor(a / b); }

    /** The CLIN match key the workbook uses: "CLIN " + 4-digit number, or the text as typed. */
    public static String clinKey(Object clin) {
        if (blank(clin)) return "";
        if (clin instanceof Number) {
            double v = ((Number) clin).doubleValue();
            return "CLIN " + String.format("%04d", Math.round(v));
        }
        return "CLIN " + clin;
    }
    /** The CLIN as shown: number as 4 digits, text as typed. */
    public static String clinText(Object clin) {
        if (blank(clin)) return "";
        if (clin instanceof Number) return String.format("%04d", Math.round(((Number) clin).doubleValue()));
        return clin.toString();
    }
    /** COUNTIF-style wildcard "prefix*" match, case-insensitive like Excel. */
    public static boolean startsWithCi(String s, String prefix) {
        return s != null && s.regionMatches(true, 0, prefix, 0, prefix.length());
    }
    public static boolean eqCi(String a, String b) { return a != null && b != null && a.equalsIgnoreCase(b); }
}
