package org.evmtracker.ui;

import org.evmtracker.calc.Checks;
import org.evmtracker.calc.Forecast;
import org.evmtracker.calc.Timeline;
import org.evmtracker.model.Line;
import org.evmtracker.model.Project;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Baseline and Forecast: one row per line, one column per period, with the line's own columns frozen
 * on the left. Baseline holds the week-by-week plan; Forecast the to-go hours or dollars by week.
 */
public class PeriodGridPanel extends JPanel implements ProjectContext.Listener {
    public enum Mode { BASELINE, FORECAST }
    private static final int P = Project.PERIODS;

    private final ProjectContext ctx;
    private final Mode mode;
    private List<Integer> lineIdx = new ArrayList<Integer>();
    private final FixedModel fixed = new FixedModel();
    private final PeriodModel periods = new PeriodModel();
    private final JTable fixedTable, periodTable;
    private final JLabel summary = new JLabel();

    public PeriodGridPanel(ProjectContext ctx, Mode mode) {
        super(new BorderLayout(4, 4));
        this.ctx = ctx;
        this.mode = mode;
        fixedTable = new JTable(fixed);
        periodTable = new JTable(periods);
        for (JTable t : new JTable[]{fixedTable, periodTable}) {
            t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            t.setRowHeight(22);
            t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
            t.getTableHeader().setReorderingAllowed(false);
            Tables.styleHeader(t);
            t.setDefaultRenderer(Object.class, new Renderer(t == periodTable));
        }
        periodTable.setSelectionModel(fixedTable.getSelectionModel());
        DefaultCellEditor ed = new DefaultCellEditor(new JTextField());
        ed.setClickCountToStart(1);
        periodTable.setDefaultEditor(Object.class, ed);
        fixedTable.setDefaultEditor(Object.class, ed);
        JScrollPane sp = new JScrollPane(periodTable);
        JViewport rh = new JViewport();
        rh.setView(fixedTable);
        sp.setRowHeaderView(fixedTable);
        sp.setCorner(JScrollPane.UPPER_LEFT_CORNER, fixedTable.getTableHeader());
        add(sp, BorderLayout.CENTER);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton jump = new JButton(mode == Mode.FORECAST ? "Jump to the first to-go week" : "Jump to the data date");
        jump.addActionListener(e -> jumpTo(ctx.engine.timeline.asOf + (mode == Mode.FORECAST ? 1 : 0)));
        top.add(jump);
        JLabel note = new JLabel(mode == Mode.BASELINE
                ? "Type planned hours (lines with budget hours) or dollars by week. The row sets the shape; the budget sets the size. Blank row = straight line."
                : "Type to-go hours (hours lines) or dollars by week, for work not yet on a purchase order. Gray weeks are at or before the data date and are ignored.");
        note.setForeground(Color.DARK_GRAY);
        top.add(note);
        add(top, BorderLayout.NORTH);
        add(summary, BorderLayout.SOUTH);
        ctx.listen(this);
        recalculated(true);
        SwingUtilities.invokeLater(() -> jumpTo(Math.max(1, ctx.engine.timeline.asOf - 2)));
    }

    void jumpTo(int period) {
        int c = Math.max(0, Math.min(P - 1, period - 1));
        periodTable.scrollRectToVisible(periodTable.getCellRect(0, Math.min(P - 1, c + 12), true));
        periodTable.scrollRectToVisible(periodTable.getCellRect(0, c, true));
    }

    @Override public void recalculated(boolean structural) {
        if (structural) {
            lineIdx = new ArrayList<Integer>();
            for (int i = 0; i < Project.MAX_LINES; i++) if (ctx.project.lines.get(i).isNamed()) lineIdx.add(i);
            fixed.fireTableStructureChanged();
            periods.fireTableStructureChanged();
            int[] w = mode == Mode.BASELINE ? new int[]{200, 60, 90, 90, 200} : new int[]{200, 60, 70, 80, 100, 100, 80, 100};
            for (int c = 0; c < w.length && c < fixedTable.getColumnCount(); c++) fixedTable.getColumnModel().getColumn(c).setPreferredWidth(w[c]);
            int total = 0; for (int x : w) total += x;
            fixedTable.setPreferredScrollableViewportSize(new Dimension(total, 400));
            for (int c = 0; c < periodTable.getColumnCount(); c++) periodTable.getColumnModel().getColumn(c).setPreferredWidth(78);
        } else {
            fixed.fireTableRowsUpdated(0, Math.max(0, lineIdx.size() - 1));
            periods.fireTableRowsUpdated(0, Math.max(0, lineIdx.size() - 1));
        }
        periodTable.getTableHeader().repaint();
        Forecast f = ctx.engine.forecast;
        summary.setText(mode == Mode.FORECAST
                ? String.format("  Estimate for uncommitted work %s  ·  to-go hours %s  ·  open commitments %s (typed on Weekly)  ·  priced risk %s  ·  forecast finish %s",
                Fmt.money(f.uncommitted), Fmt.num(f.toGoHours), Fmt.money(f.openCommit), Fmt.money(f.pricedRisk), Fmt.date(f.finishInForce))
                : String.format("  PV to date %s of BAC %s at the data date (%s)",
                Fmt.money(ctx.engine.timeline.pv[ctx.engine.timeline.asOf]), Fmt.money(ctx.engine.timeline.bac), Fmt.date(ctx.engine.timeline.dataDate)));
    }

    private Line line(int r) { return ctx.project.lines.get(lineIdx.get(r)); }
    private Double[] row(int r) { return mode == Mode.BASELINE ? line(r).baseline : line(r).toGo; }

    class FixedModel extends AbstractTableModel {
        final String[] base = {"Line", "Plan in", "Budget", "Plan typed", "Plan check"};
        final String[] fc = {"Line", "Plan in", "$/hr used", "$/hr override", "Typed ETC or risk ($)", "Estimate used ($)", "To-go hours", "Estimate comes from"};
        String[] names() { return mode == Mode.BASELINE ? base : fc; }
        public int getRowCount() { return lineIdx.size(); }
        public int getColumnCount() { return names().length; }
        public String getColumnName(int c) { return names()[c]; }
        public Object getValueAt(int r, int c) {
            int i = lineIdx.get(r);
            Timeline t = ctx.engine.timeline;
            Forecast f = ctx.engine.forecast;
            if (c == 0) return t.shownAs[i];
            if (c == 1) return f.planIn[i];
            if (mode == Mode.BASELINE) {
                if (c == 2) return "Hours".equals(f.planIn[i]) ? Fmt.excel(t.budgetHours[i], "#,##0") + " h" : Fmt.money(t.budget[i]);
                if (c == 3) return Fmt.excel(t.planTyped[i], "#,##0");
                return Checks.planCheck(line(r), t, f, i);
            }
            switch (c) {
                case 2: return f.rate[i] == null ? "" : Fmt.money2(f.rate[i]);
                case 3: return line(r).rateOverride == null ? "" : Fmt.money2(line(r).rateOverride);
                case 4: return line(r).typedEtc == null ? "" : Fmt.money(line(r).typedEtc);
                case 5: return f.estimate[i] == null ? "" : Fmt.money(f.estimate[i]);
                case 6: return f.toGoHrs[i] == null ? "" : Fmt.num(f.toGoHrs[i]);
                default: return f.source[i];
            }
        }
        public boolean isCellEditable(int r, int c) { return mode == Mode.FORECAST && (c == 3 || c == 4); }
        public void setValueAt(Object v, int r, int c) {
            try {
                Double d = Fmt.parseNumber(v == null ? null : v.toString());
                if (c == 3) line(r).rateOverride = d; else line(r).typedEtc = d;
                ctx.changed();
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(PeriodGridPanel.this, "'" + v + "' is not a number.", "Not saved", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    class PeriodModel extends AbstractTableModel {
        public int getRowCount() { return lineIdx.size(); }
        public int getColumnCount() { return P; }
        public String getColumnName(int c) {
            int k = c + 1;
            if (k == ctx.engine.timeline.asOf)
                return "<html><center><font color='#1f5ca8'><b>P" + k + " ◆</b><br><b>" + Fmt.date(ctx.engine.timeline.pend[k]) + "</b></font></center></html>";
            return "<html><center>P" + k + "<br>" + Fmt.date(ctx.engine.timeline.pend[k]) + "</center></html>";
        }
        public Object getValueAt(int r, int c) {
            Double v = row(r)[c + 1];
            return v == null ? "" : Fmt.general(v);
        }
        public boolean isCellEditable(int r, int c) { return !"Risk".equals(ctx.engine.forecast.planIn[lineIdx.get(r)]); }
        public void setValueAt(Object v, int r, int c) {
            try {
                row(r)[c + 1] = Fmt.parseNumber(v == null ? null : v.toString());
                ctx.changed();
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(PeriodGridPanel.this, "'" + v + "' is not a number.", "Not saved", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    class Renderer extends DefaultTableCellRenderer {
        final boolean periodCells;
        Renderer(boolean p) { periodCells = p; }
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
            int i = lineIdx.get(r);
            Timeline tl = ctx.engine.timeline;
            l.setHorizontalAlignment(periodCells || c >= 2 ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (sel) return l;
            l.setForeground(Color.BLACK);
            if (periodCells) {
                int k = c + 1;
                boolean gray = mode == Mode.FORECAST ? k <= tl.asOf
                        : (tl.pend[k] < tl.lineStart[i] - 6 || tl.pend[k - 1] >= tl.lineFinish[i]);
                if ("Risk".equals(ctx.engine.forecast.planIn[i])) gray = true;
                l.setBackground(Tables.stripe(gray ? new Color(225, 225, 225) : Tables.INPUT_BG, r));
                l.setForeground(Tables.INPUT_FG);
                // the data-date week: outlined in blue so it is easy to find among 265 columns
                if (k == tl.asOf) l.setBorder(BorderFactory.createMatteBorder(0, 2, 0, 2, Tables.CURRENT_WEEK));
            } else {
                boolean input = t.getModel().isCellEditable(r, c);
                l.setBackground(Tables.stripe(input ? Tables.INPUT_BG : Tables.CALC_BG, r));
                if (input) l.setForeground(Tables.INPUT_FG);
                String s = String.valueOf(v);
                if (s.equals(Forecast.BUDGET_LEFT) || s.startsWith("Plan is")) l.setBackground(new Color(255, 230, 170));
            }
            return l;
        }
    }
}
