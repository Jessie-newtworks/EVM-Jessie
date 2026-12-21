package org.evmtracker.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.util.List;

/** Builds the editable tables used on the input screens. */
public final class Tables {
    private Tables() {}
    public static final Color INPUT_BG = new Color(235, 243, 255);
    public static final Color CALC_BG = new Color(246, 246, 246);
    public static final Color INPUT_FG = new Color(0, 51, 170);
    /** The data-date (current) week on the period grids. */
    public static final Color CURRENT_WEEK = new Color(31, 92, 168);

    /** Every other row a shade darker, so a long row is easy to follow across the screen. */
    public static Color stripe(Color base, int row) {
        if (row % 2 == 0) return base;
        return new Color(Math.max(0, base.getRed() - 9), Math.max(0, base.getGreen() - 8), Math.max(0, base.getBlue() - 6));
    }

    /** Bold column headings and light grid lines, the same on every table. */
    public static void styleHeader(JTable t) {
        t.getTableHeader().setFont(t.getTableHeader().getFont().deriveFont(Font.BOLD));
        t.setGridColor(new Color(218, 222, 228));
        t.setShowGrid(true);
    }

    public static <T> JTable table(final ListTableModel<T> model) {
        final JTable t = new JTable(model) {
            @Override public TableCellEditor getCellEditor(int row, int column) {
                Col<T> col = model.col(convertColumnIndexToModel(column));
                String[] ch = col.currentChoices();
                if (ch != null && col.editable()) {
                    String[] items = new String[ch.length + 1];
                    items[0] = "";
                    System.arraycopy(ch, 0, items, 1, ch.length);
                    JComboBox<String> box = new JComboBox<String>(items);
                    box.setEditable(col.kind == Col.Kind.CLIN);
                    return new DefaultCellEditor(box);
                }
                return super.getCellEditor(row, column);
            }
        };
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        t.setRowHeight(22);
        t.setSurrendersFocusOnKeystroke(true);
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        t.getTableHeader().setReorderingAllowed(false);
        styleHeader(t);
        t.setDefaultRenderer(Object.class, new ColRenderer<T>(model));
        t.setDefaultEditor(Object.class, new TextEditor<T>(model));
        for (int c = 0; c < model.getColumnCount(); c++) {
            TableColumn tc = t.getColumnModel().getColumn(c);
            tc.setPreferredWidth(model.col(c).width);
        }
        return t;
    }

    /** Shows a cell with its column's format: blue on a tint where it can be typed, gray where it is worked out. */
    static class ColRenderer<T> extends DefaultTableCellRenderer {
        private final ListTableModel<T> model;
        ColRenderer(ListTableModel<T> m) { model = m; }
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            Col<T> col = model.col(t.convertColumnIndexToModel(c));
            Component comp = super.getTableCellRendererComponent(t, col.show(v), sel, foc, r, c);
            JLabel l = (JLabel) comp;
            l.setHorizontalAlignment(v instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (!sel) {
                l.setBackground(stripe(col.editable() ? INPUT_BG : CALC_BG, r));
                l.setForeground(col.editable() ? INPUT_FG : Color.BLACK);
                String s = col.show(v);
                if (s.startsWith("Budget left") || s.equals("LOOK") || (col.title.equals("Row check") && !s.isEmpty() && !s.equals("OK")))
                    l.setBackground(stripe(new Color(255, 230, 170), r));
            }
            return comp;
        }
    }

    /** Edits a cell as the text it shows (so 8.0% is edited as "8.0%"). */
    static class TextEditor<T> extends DefaultCellEditor {
        private final ListTableModel<T> model;
        TextEditor(ListTableModel<T> m) { super(new JTextField()); model = m; setClickCountToStart(1); }
        @Override public Component getTableCellEditorComponent(JTable t, Object v, boolean sel, int r, int c) {
            Col<T> col = model.col(t.convertColumnIndexToModel(c));
            String shown = col.show(v);
            if (v instanceof Double && (col.kind == Col.Kind.NUMBER || col.kind == Col.Kind.MONEY)) shown = Fmt.general((Double) v);
            JTextField f = (JTextField) super.getTableCellEditorComponent(t, shown, sel, r, c);
            f.selectAll();
            return f;
        }
    }

    public static JPanel withButtons(JComponent center, List<JButton> buttons, String note) {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(new JScrollPane(center), BorderLayout.CENTER);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JButton b : buttons) bar.add(b);
        if (note != null) { JLabel n = new JLabel(note); n.setForeground(Color.DARK_GRAY); bar.add(n); }
        p.add(bar, BorderLayout.NORTH);
        return p;
    }
}
