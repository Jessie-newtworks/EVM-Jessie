package org.evmtracker.ui;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/** A table over a list of rows, one {@link Col} per column. Edits call {@code onChange}. */
public class ListTableModel<T> extends AbstractTableModel {
    protected List<T> rows;
    protected final List<Col<T>> cols;
    private final Runnable onChange;

    public ListTableModel(List<T> rows, List<Col<T>> cols, Runnable onChange) {
        this.rows = rows; this.cols = cols; this.onChange = onChange;
    }
    public void setRows(List<T> rows) { this.rows = rows; fireTableDataChanged(); }
    public List<T> rows() { return rows; }
    public Col<T> col(int c) { return cols.get(c); }
    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return cols.size(); }
    @Override public String getColumnName(int c) { return cols.get(c).title; }
    @Override public Object getValueAt(int r, int c) { return cols.get(c).getter.apply(rows.get(r)); }
    @Override public boolean isCellEditable(int r, int c) { return cols.get(c).editable(); }
    @Override public void setValueAt(Object v, int r, int c) {
        Col<T> col = cols.get(c);
        Object stored;
        try {
            stored = v instanceof String ? col.parse((String) v) : v;
        } catch (IllegalArgumentException e) {
            javax.swing.JOptionPane.showMessageDialog(null, e.getMessage(), "Not saved", javax.swing.JOptionPane.WARNING_MESSAGE);
            return;
        }
        col.setter.accept(rows.get(r), stored);
        if (onChange != null) onChange.run();
    }
}
