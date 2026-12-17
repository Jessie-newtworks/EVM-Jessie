package org.evmtracker.ui;

import org.apache.poi.ss.util.CellReference;
import org.evmtracker.calc.Grid;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * A read-only view of a calculated workbook sheet (Detail, Checks): the template's labels and number
 * formats with the engine's values, row for row, so a figure can be found where it is in Excel.
 */
public class SheetGridPanel extends JPanel {
    private final SheetLayout layout;
    private final Model model = new Model();
    private final JTable table;
    private Grid grid;
    private List<Integer> rows = new ArrayList<Integer>();
    private final java.util.function.IntPredicate hideRow;

    /** @param hideRow rows (1-based) to leave out, such as spare line rows with no line */
    public SheetGridPanel(String sheet, java.util.function.IntPredicate hideRow) {
        super(new BorderLayout());
        this.layout = new SheetLayout(sheet);
        this.hideRow = hideRow;
        this.table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setRowHeight(20);
        table.setShowGrid(true);
        table.setGridColor(new Color(225, 225, 225));
        table.setDefaultRenderer(Object.class, new Renderer());
        table.getTableHeader().setReorderingAllowed(false);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    public void show(Grid g) {
        this.grid = g;
        rows = new ArrayList<Integer>();
        for (int r = 1; r <= layout.maxRow + 1; r++) {
            if (hideRow != null && hideRow.test(r)) continue;
            boolean any = false;
            for (int c = 0; c <= layout.maxCol && !any; c++) {
                String a = CellReference.convertNumToColString(c) + r;
                SheetLayout.Cell lc = layout.cells.get(a);
                Object v = g.get(a);
                if ((lc != null && !lc.formula && !lc.text.isEmpty()) || (v != null && !"".equals(v))) any = true;
            }
            if (any) rows.add(r);
            else if (!rows.isEmpty() && rows.get(rows.size() - 1) == r - 1) rows.add(-r); // keep one blank row as a spacer
        }
        model.fireTableStructureChanged();
        for (int c = 0; c < table.getColumnCount(); c++) {
            TableColumn tc = table.getColumnModel().getColumn(c);
            Double w = layout.widths.get(c);
            if ("Detail".equals(layout.sheet) && c == 2) w = 16.0;
            if ("Checks".equals(layout.sheet) && c == 3) w = 120.0;
            tc.setPreferredWidth((int) Math.round((w == null ? 10 : w) * 7.5));
        }
    }

    String text(int r, int c) {
        if (r < 0) return "";
        String a = CellReference.convertNumToColString(c) + r;
        SheetLayout.Cell lc = layout.cells.get(a);
        Object v = grid == null ? null : grid.get(a);
        if (v == null) return lc != null && !lc.formula ? lc.text : "";
        if (v instanceof Double) return Fmt.excel((Double) v, lc == null ? "General" : lc.fmt);
        return v.toString();
    }

    class Model extends AbstractTableModel {
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return layout.maxCol + 1; }
        public String getColumnName(int c) { return CellReference.convertNumToColString(c); }
        public Object getValueAt(int r, int c) { return text(rows.get(r), c); }
    }

    class Renderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
            int row = rows.get(r);
            String a = CellReference.convertNumToColString(c) + Math.abs(row);
            SheetLayout.Cell lc = layout.cells.get(a);
            Object val = grid == null ? null : grid.get(a);
            l.setHorizontalAlignment(val instanceof Double ? SwingConstants.RIGHT : SwingConstants.LEFT);
            boolean header = lc != null && lc.bold;
            l.setFont(l.getFont().deriveFont(header ? Font.BOLD : Font.PLAIN));
            String s = String.valueOf(v);
            if (!sel) {
                l.setBackground(Color.WHITE);
                l.setForeground(Color.BLACK);
                if ("LOOK".equals(s) || "NOTIFY".equals(s) || "OVERRUN".equals(s) || "UNDERRUN".equals(s)) {
                    l.setBackground(new Color(255, 230, 170));
                }
                if (c == 0 && header && row > 0) l.setBackground(new Color(232, 238, 247));
            }
            l.setToolTipText(row > 0 ? layout.sheet + "!" + a + (s.length() > 40 ? "  " + s : "") : null);
            return l;
        }
    }
}
