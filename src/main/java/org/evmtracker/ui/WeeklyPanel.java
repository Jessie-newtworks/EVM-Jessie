package org.evmtracker.ui;

import org.evmtracker.calc.Timeline;
import org.evmtracker.model.Line;
import org.evmtracker.model.Project;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.evmtracker.calc.Xl.eqCi;

/**
 * The weekly routine for one period at a time: the Financial Analyst's hours, cost and project totals,
 * Production's progress and the Project Manager's outlook, all for the week picked at the top.
 */
public class WeeklyPanel extends JPanel implements ProjectContext.Listener {
    private static final int P = Project.PERIODS;
    private final ProjectContext ctx;
    private final JComboBox<String> week = new JComboBox<String>();
    private int period = 1;
    private List<Integer> lineIdx = new ArrayList<Integer>();
    private final LinesModel lines = new LinesModel();
    private final ProjModel proj = new ProjModel();
    private final JLabel status = new JLabel();
    private boolean updatingCombo;

    public WeeklyPanel(ProjectContext ctx) {
        super(new BorderLayout(6, 6));
        this.ctx = ctx;
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Week:"));
        top.add(week);
        JButton next = new JButton("Next week to fill in");
        next.addActionListener(e -> select(Math.min(P, ctx.engine.timeline.lastRep + 1)));
        top.add(next);
        top.add(status);
        week.addActionListener(e -> { if (!updatingCombo && week.getSelectedIndex() >= 0) { period = week.getSelectedIndex() + 1; refreshAll(); } });
        add(top, BorderLayout.NORTH);

        JTable lt = new JTable(lines);
        JTable pt = new JTable(proj);
        for (JTable t : new JTable[]{lt, pt}) {
            t.setRowHeight(22);
            t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
            t.getTableHeader().setReorderingAllowed(false);
            Tables.styleHeader(t);
            DefaultCellEditor ed = new DefaultCellEditor(new JTextField());
            ed.setClickCountToStart(1);
            t.setDefaultEditor(Object.class, ed);
            t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                    JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, s, f, r, c);
                    boolean in = tb.getModel().isCellEditable(r, c);
                    l.setHorizontalAlignment(c >= 2 || (tb == pt && c == 1) ? SwingConstants.RIGHT : SwingConstants.LEFT);
                    if (!s) { l.setBackground(Tables.stripe(in ? Tables.INPUT_BG : Tables.CALC_BG, r)); l.setForeground(in ? Tables.INPUT_FG : Color.BLACK); }
                    return l;
                }
            });
        }
        int[] w = {220, 90, 90, 110, 90, 90, 110, 90, 80};
        for (int c = 0; c < w.length; c++) lt.getColumnModel().getColumn(c).setPreferredWidth(w[c]);
        pt.getColumnModel().getColumn(0).setPreferredWidth(300);
        pt.getColumnModel().getColumn(1).setPreferredWidth(260);
        pt.getColumnModel().getColumn(2).setPreferredWidth(200);

        JPanel center = new JPanel(new BorderLayout(4, 4));
        JLabel h1 = new JLabel("  Lines — Financial Analyst (hours, cost from the Costpoint week-end report) and Production (progress)");
        h1.setFont(h1.getFont().deriveFont(Font.BOLD));
        center.add(h1, BorderLayout.NORTH);
        center.add(new JScrollPane(lt), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        JLabel h2 = new JLabel("  Project level — Financial Analyst and Project Manager (blank = no change)");
        h2.setFont(h2.getFont().deriveFont(Font.BOLD));
        bottom.add(h2, BorderLayout.NORTH);
        JScrollPane ps = new JScrollPane(pt);
        ps.setPreferredSize(new Dimension(600, 280));
        bottom.add(ps, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, center, bottom);
        split.setResizeWeight(0.6);
        add(split, BorderLayout.CENTER);
        ctx.listen(this);
        recalculated(true);
        select(Math.min(P, Math.max(1, ctx.engine.timeline.lastRep + 1)));
    }

    void select(int k) { period = k; refreshAll(); }

    private void refreshAll() {
        Timeline t = ctx.engine.timeline;
        updatingCombo = true;
        DefaultComboBoxModel<String> m = new DefaultComboBoxModel<String>();
        for (int k = 1; k <= P; k++) {
            String s = "Period " + k + "  ·  ending " + Fmt.date(t.pend[k]);
            if (k == t.asOf) s += "  ·  data date";
            else if (t.reported[k] == 1) s += "  ·  reported";
            m.addElement(s);
        }
        week.setModel(m);
        week.setSelectedIndex(period - 1);
        updatingCombo = false;
        lines.fireTableDataChanged();
        proj.fireTableDataChanged();
        String hb = "This week".equals(ctx.project.hoursBasis) ? "this week" : "to date";
        String cb = "This week".equals(ctx.project.costBasis) ? "this week" : "to date";
        String ub = "This week".equals(ctx.project.unitsBasis) ? "this week" : "to date";
        status.setText("   Hours are typed " + hb + ", cost " + cb + ", units " + ub + " (Setup).  "
                + ("to date".equals(hb) ? "A blank cell means no change." : "A blank cell means zero."));
    }

    @Override public void recalculated(boolean structural) {
        if (structural) {
            lineIdx = new ArrayList<Integer>();
            for (int i = 0; i < Project.MAX_LINES; i++) if (ctx.project.lines.get(i).isNamed()) lineIdx.add(i);
            refreshAll();
        } else {
            lines.fireTableRowsUpdated(0, Math.max(0, lineIdx.size() - 1));
            proj.fireTableRowsUpdated(0, proj.getRowCount() - 1);
        }
    }

    private static Double parse(Object v) { return Fmt.parseNumber(v == null ? null : v.toString()); }
    private void bad(Object v) {
        JOptionPane.showMessageDialog(this, "'" + v + "' is not valid here.", "Not saved", JOptionPane.WARNING_MESSAGE);
    }

    class LinesModel extends AbstractTableModel {
        final String[] names = {"Line", "Cost type", "Hours (typed)", "Cost $ (typed)", "Progress (typed)", "Hours to date", "Cost to date ($)", "Progress to date", "Earned %"};
        public int getRowCount() { return lineIdx.size(); }
        public int getColumnCount() { return names.length; }
        public String getColumnName(int c) { return names[c]; }
        Line line(int r) { return ctx.project.lines.get(lineIdx.get(r)); }
        boolean progressApplies(Line l) { return !eqCi(l.earnedBy, "Level of effort") && !eqCi(l.earnedBy, "Risk"); }
        public Object getValueAt(int r, int c) {
            int i = lineIdx.get(r);
            Line l = line(r);
            Timeline t = ctx.engine.timeline;
            switch (c) {
                case 0: return t.shownAs[i];
                case 1: return l.isRisk() ? "Risk line" : (l.costType == null ? "" : l.costType);
                case 2: return l.hours[period] == null ? "" : Fmt.general(l.hours[period]);
                case 3: return l.cost[period] == null ? "" : Fmt.money2(l.cost[period]);
                case 4: return !progressApplies(l) ? "—" : l.progress[period] == null ? "" :
                        eqCi(l.earnedBy, "Percent") ? Fmt.pct(l.progress[period]) : Fmt.general(l.progress[period]);
                case 5: return Fmt.num(t.hrs[i][period]);
                case 6: return Fmt.money2(t.cost[i][period]);
                case 7: return eqCi(l.earnedBy, "Percent") ? Fmt.pct(t.prog[i][period]) : progressApplies(l) ? Fmt.general(t.prog[i][period]) : "";
                default: return Fmt.pct(t.earnedPct[i][period]);
            }
        }
        public boolean isCellEditable(int r, int c) { return c == 2 || c == 3 || (c == 4 && progressApplies(line(r))); }
        public void setValueAt(Object v, int r, int c) {
            Line l = line(r);
            try {
                if (c == 4 && eqCi(l.earnedBy, "Percent")) l.progress[period] = Fmt.parsePercent(v == null ? null : v.toString());
                else {
                    Double d = parse(v);
                    if (c == 2) l.hours[period] = d; else if (c == 3) l.cost[period] = d; else l.progress[period] = d;
                }
                ctx.changed();
            } catch (RuntimeException e) { bad(v); }
        }
    }

    class ProjModel extends AbstractTableModel {
        final String[] labels = {"Costpoint close week? (Y)", "Preliminary numbers? (Y)", "Open commitments, in EAC ($) — type every week",
                "Finance EAC booked ($)", "Billed labor value, T&M ($)", "Forecast finish (date)", "Top risk (one line)", "Next milestone",
                "Next milestone date", "Commentary (one line)"};
        public int getRowCount() { return labels.length; }
        public int getColumnCount() { return 3; }
        public String getColumnName(int c) { return c == 0 ? "Item" : c == 1 ? "Typed this week" : "In force at this week"; }
        public Object getValueAt(int r, int c) {
            Project p = ctx.project;
            Timeline t = ctx.engine.timeline;
            int k = period;
            if (c == 0) return labels[r];
            if (c == 1) {
                switch (r) {
                    case 0: return s(p.closeWeek[k]);
                    case 1: return s(p.preliminary[k]);
                    case 2: return p.openCommitments[k] == null ? "" : Fmt.money2(p.openCommitments[k]);
                    case 3: return p.financeEac[k] == null ? "" : Fmt.money(p.financeEac[k]);
                    case 4: return p.billedLabor[k] == null ? "" : Fmt.money2(p.billedLabor[k]);
                    case 5: return Fmt.date(p.forecastFinish[k]);
                    case 6: return s(p.topRisk[k]);
                    case 7: return s(p.nextMilestone[k]);
                    case 8: return Fmt.date(p.nextMilestoneDate[k]);
                    default: return s(p.commentary[k]);
                }
            }
            switch (r) {
                case 2: return Fmt.money2(t.openCommit[k]);
                case 3: return Fmt.money(t.financeEac[k]);
                case 4: return Fmt.money2(t.billed[k]);
                case 5: return Fmt.date(t.pmFinish[k]);
                case 6: return t.topRisk[k];
                case 7: return t.milestone[k];
                case 8: return Fmt.date(t.milestoneDate[k]);
                case 9: return t.commentary[k];
                default: return "";
            }
        }
        String s(String v) { return v == null ? "" : v; }
        public boolean isCellEditable(int r, int c) { return c == 1 && (r != 4 || ctx.project.isTm()); }
        public void setValueAt(Object v, int r, int c) {
            Project p = ctx.project;
            int k = period;
            String txt = v == null ? "" : v.toString().trim();
            try {
                switch (r) {
                    case 0: p.closeWeek[k] = yes(txt); break;
                    case 1: p.preliminary[k] = yes(txt); break;
                    case 2: p.openCommitments[k] = parse(txt); break;
                    case 3: p.financeEac[k] = parse(txt); break;
                    case 4: p.billedLabor[k] = parse(txt); break;
                    case 5: p.forecastFinish[k] = Fmt.parseDate(txt); break;
                    case 6: p.topRisk[k] = txt.isEmpty() ? null : txt; break;
                    case 7: p.nextMilestone[k] = txt.isEmpty() ? null : txt; break;
                    case 8: p.nextMilestoneDate[k] = Fmt.parseDate(txt); break;
                    default: p.commentary[k] = txt.isEmpty() ? null : txt;
                }
                ctx.changed();
            } catch (RuntimeException e) { bad(v); }
        }
        String yes(String t) {
            if (t.isEmpty()) return null;
            if (t.equalsIgnoreCase("y") || t.equalsIgnoreCase("yes")) return "Y";
            throw new IllegalArgumentException(t);
        }
    }
}
