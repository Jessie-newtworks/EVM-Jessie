package org.evmtracker.ui;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** One column of an editable table: how to show a row's value and, when editable, how to store what is typed. */
public class Col<T> {
    public enum Kind { TEXT, NUMBER, MONEY, PERCENT, DATE, CHOICE, CLIN, CALC }

    public final String title;
    public final Kind kind;
    public final Function<T, Object> getter;
    public final BiConsumer<T, Object> setter;
    public String[] choices;
    public java.util.function.Supplier<String[]> choiceSupplier;
    public int width = 90;
    public String format;   // display format for numbers

    public Col(String title, Kind kind, Function<T, Object> getter, BiConsumer<T, Object> setter) {
        this.title = title; this.kind = kind; this.getter = getter; this.setter = setter;
    }
    public static <T> Col<T> calc(String title, Function<T, Object> getter) { return new Col<T>(title, Kind.CALC, getter, null); }
    public Col<T> width(int w) { width = w; return this; }
    public Col<T> choices(String... c) { choices = c; return this; }
    public Col<T> format(String f) { format = f; return this; }
    public Col<T> choices(java.util.function.Supplier<String[]> s) { choiceSupplier = s; return this; }
    public String[] currentChoices() { return choiceSupplier != null ? choiceSupplier.get() : choices; }
    public boolean editable() { return setter != null; }

    /** Text shown in the cell. */
    public String show(Object v) {
        if (v == null) return "";
        if (v instanceof Double) {
            double d = (Double) v;
            switch (kind) {
                case DATE: return Fmt.date(d);
                case PERCENT: return format != null ? Fmt.excel(d, format) : Fmt.excel(d, "0.0%");
                case MONEY: return format != null ? Fmt.excel(d, format) : Fmt.excel(d, "$#,##0.00");
                default: return format != null ? Fmt.excel(d, format) : Fmt.general(d);
            }
        }
        return v.toString();
    }

    /** Converts typed text into the stored value; throws IllegalArgumentException with a readable message. */
    public Object parse(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            switch (kind) {
                case NUMBER: case MONEY: return Fmt.parseNumber(s);
                case PERCENT: return Fmt.parsePercent(s);
                case DATE: return Fmt.parseDate(s);
                case CLIN: {
                    String t = s.trim();
                    return t.matches("\\d+") && !t.startsWith("0") ? (Object) Double.valueOf(t) : t;
                }
                default: return s.trim();
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + s + "' is not a number");
        }
    }
}
