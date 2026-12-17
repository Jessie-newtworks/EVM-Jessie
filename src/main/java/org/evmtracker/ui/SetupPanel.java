package org.evmtracker.ui;

import org.evmtracker.model.Project;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/** The Setup sheet as a list of items: contract, project, entry rules, calendar, limits, cost types and reserve. */
public class SetupPanel extends JPanel implements ProjectContext.Listener {
    static class Item {
        final String section, label, note;
        final Col<Project> col;
        final BooleanSupplier applies;
        Item(String section, String label, Col<Project> col, BooleanSupplier applies, String note) {
            this.section = section; this.label = label; this.col = col; this.applies = applies; this.note = note;
        }
    }

    private final ProjectContext ctx;
    private final List<Item> items = new ArrayList<Item>();
    private final Model model = new Model();
    private final JTable table;

    public SetupPanel(final ProjectContext ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        final Project p = ctx.project;
        BooleanSupplier all = () -> true, ffp = p::isFfp, notFfp = () -> !p.isFfp(), cp = p::isCp, tm = p::isTm, loe = p::isLoe;
        String s = "CONTRACT — Contracts";
        add(s, "Contract type", choice(q -> q.contractType, (q, v) -> q.contractType = v, "FFP", "CPFF-LOE", "CPFF-Completion", "T&M"), all, "Decides which rows below apply.");
        add(s, "Contract / task order no.", text(q -> q.contractNo, (q, v) -> q.contractNo = v), all, null);
        add(s, "Customer / activity", text(q -> q.customer, (q, v) -> q.customer = v), all, null);
        add(s, "Description", text(q -> q.description, (q, v) -> q.description = v), all, null);
        add(s, "Period of performance start", date(q -> q.popStart, (q, v) -> q.popStart = v), all, "Drives the weekly calendar. Do not change it once a week has been typed.");
        add(s, "Period of performance end", date(q -> q.popEnd, (q, v) -> q.popEnd = v), all, null);
        add(s, "Incrementally funded? (Y/N)", choice(q -> q.incrementallyFunded, (q, v) -> q.incrementallyFunded = v, "Y", "N"), notFfp, "Y = Limitation of Funds (52.232-22). N = Limitation of Cost (52.232-20).");
        add(s, "Firm fixed price — original ($)", money(q -> q.ffpPrice, (q, v) -> q.ffpPrice = v), ffp, "FFP only. Changes go on Mods.");
        add(s, "Estimated cost — original ($)", money(q -> q.estCost, (q, v) -> q.estCost = v), cp, "CPFF only.");
        add(s, "Fixed fee — original ($)", money(q -> q.fixedFee, (q, v) -> q.fixedFee = v), cp, "CPFF only. Blank = the fee the Lines imply.");
        add(s, "Ceiling price — original ($)", money(q -> q.ceiling, (q, v) -> q.ceiling = v), tm, "T&M only.");
        add(s, "Level of effort — original (hours)", num(q -> q.loeHours, (q, v) -> q.loeHours = v), loe, "CPFF-LOE only.");
        add(s, "FFP revenue recognition method", choice(q -> q.ffpRevenueMethod, (q, v) -> q.ffpRevenueMethod = v, "Cost-to-cost", "Output"), ffp, null);
        s = "PROJECT — Project Manager";
        add(s, "Program", text(q -> q.program, (q, v) -> q.program = v), all, null);
        add(s, "Program / project manager", text(q -> q.projectManager, (q, v) -> q.projectManager = v), all, null);
        add(s, "Project status", choice(q -> q.projectStatus, (q, v) -> q.projectStatus = v, "Active", "On hold", "Closed"), all, null);
        add(s, "Default loaded labor rate ($/hr)", money(q -> q.defaultRate, (q, v) -> q.defaultRate = v), all, "Used on Forecast only when a labor line has no actuals and no budget rate.");
        add(s, "Baseline approved on (date, optional)", date(q -> q.baselineApproved, (q, v) -> q.baselineApproved = v), all, null);
        s = "HOW ACTUALS ARE TYPED — set once at project start";
        add(s, "Hours are typed as", choice(q -> q.hoursBasis, (q, v) -> q.hoursBasis = v, "To date", "This week"), all, "To date: blank = no change.  This week: blank = zero.");
        add(s, "Cost is typed as", choice(q -> q.costBasis, (q, v) -> q.costBasis = v, "To date", "This week"), all, null);
        add(s, "Units complete are typed as", choice(q -> q.unitsBasis, (q, v) -> q.unitsBasis = v, "To date", "This week"), all, "Percent-complete lines are always cumulative.");
        s = "CALENDAR";
        add(s, "Status period frequency", choice(q -> q.frequency, (q, v) -> q.frequency = v, "Weekly", "Biweekly", "Monthly"), all, null);
        add(s, "Week-ending day", choice(q -> q.weekEndingDay, (q, v) -> q.weekEndingDay = v, "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"), all, null);
        add(s, "First period end — override (optional)", date(q -> q.firstEndOverride, (q, v) -> q.firstEndOverride = v), all, null);
        s = "LIMITATION OF COST / FUNDS — Contracts (cost-type and T&M only)";
        add(s, "Notification threshold (%) — blank = default", pct(q -> q.notifyThreshold, (q, v) -> q.notifyThreshold = v), notFfp, "Default 75% (85% of ceiling for T&M).");
        add(s, "Look-ahead window (days) — blank = default", num(q -> q.lookAheadDays, (q, v) -> q.lookAheadDays = v), notFfp, "Default 60 days (30 for T&M).");
        add(s, "Burn-rate lookback (days)", num(q -> q.burnLookbackDays, (q, v) -> q.burnLookbackDays = v), notFfp, null);
        add(s, "Include fee earned in the funds test? (Y/N)", choice(q -> q.includeFeeInFundsTest, (q, v) -> q.includeFeeInFundsTest = v, "Y", "N"), cp, null);
        add(s, "Underrun notification trigger (%)", pct(q -> q.underrunTrigger, (q, v) -> q.underrunTrigger = v), cp, null);
        s = "VIEW AND CHECK THRESHOLDS";
        add(s, "View as of period # — blank = latest reported week", num(q -> q.viewAsOfPeriod, (q, v) -> q.viewAsOfPeriod = v), all, "Type a period number to look back; clear it to return.");
        add(s, "Check: cost jump in one period (% of budget)", pct(q -> q.checkCostJump, (q, v) -> q.checkCostJump = v), all, null);
        add(s, "Check: stale-progress window (periods)", num(q -> q.checkStaleWindow, (q, v) -> q.checkStaleWindow = v), all, null);
        s = "COST TYPES AND FEE — name (Project Manager) and fee % (Contracts)";
        for (int i = 0; i < Project.COST_TYPES; i++) {
            final int k = i;
            add(s, "Cost type " + (i + 1) + " — name", text(q -> q.costTypeName[k], (q, v) -> q.costTypeName[k] = v), all, null);
            add(s, "Cost type " + (i + 1) + " — fee %", pct(q -> q.costTypeFee[k], (q, v) -> q.costTypeFee[k] = v), notFfp,
                    i == 0 ? "CPFF: fee % × the line's actual cost. T&M: handling % on non-labor lines." : null);
        }
        s = "MANAGEMENT RESERVE — Financial Analyst";
        add(s, "Management reserve factor (%)", pct(q -> q.reserveFactor, (q, v) -> q.reserveFactor = v), all, "Typically 5%, or 0 for none.");
        add(s, "Fiscal year starts in (month)", choice(q -> q.fiscalYearStartMonth, (q, v) -> q.fiscalYearStartMonth = v,
                "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"), all, null);
        for (int i = 0; i < Project.RESERVE_YEARS; i++) {
            final int k = i;
            add(s, (i == 6 ? "Year 7 and later" : "Year " + (i + 1)) + " — escalation factor", pct(q -> q.escalation[k], (q, v) -> q.escalation[k] = v), all,
                    i == 0 ? "100% leaves the year unchanged; 103% raises it 3%. Blank = 100%." : null);
        }
        add(s, "Reserve on ODC — non-labor cost? (Y/N)", choice(q -> q.reserveOnOdc, (q, v) -> q.reserveOnOdc = v, "Y", "N"), all, "Blank counts as Y.");
        add(s, "Reserve on ODC — open commitments? (Y/N)", choice(q -> q.reserveOnCommitments, (q, v) -> q.reserveOnCommitments = v, "Y", "N"), all, null);
        add(s, "Reserve on the fee? (Y/N)", choice(q -> q.reserveOnFee, (q, v) -> q.reserveOnFee = v, "Y", "N"), cp, null);

        table = new JTable(model) {
            @Override public TableCellEditor getCellEditor(int row, int column) {
                Item it = items.get(row);
                if (column == 1 && it.col.choices != null) {
                    String[] ch = new String[it.col.choices.length + 1];
                    ch[0] = "";
                    System.arraycopy(it.col.choices, 0, ch, 1, it.col.choices.length);
                    return new DefaultCellEditor(new JComboBox<String>(ch));
                }
                return new DefaultCellEditor(new JTextField());
            }
        };
        table.setRowHeight(22);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.getColumnModel().getColumn(0).setPreferredWidth(330);
        table.getColumnModel().getColumn(1).setPreferredWidth(170);
        table.getColumnModel().getColumn(2).setPreferredWidth(560);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                Item it = items.get(r);
                boolean header = it.col == null;
                boolean applies = it.applies.getAsBoolean();
                l.setFont(l.getFont().deriveFont(header ? Font.BOLD : Font.PLAIN));
                if (!sel) {
                    l.setBackground(header ? new Color(232, 238, 247) : c == 1 ? (applies ? Tables.INPUT_BG : new Color(225, 225, 225)) : Color.WHITE);
                    l.setForeground(c == 1 ? Tables.INPUT_FG : c == 2 ? Color.DARK_GRAY : Color.BLACK);
                }
                return l;
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);
        ctx.listen(this);
    }

    private String lastSection;
    private void add(String section, String label, Col<Project> col, BooleanSupplier applies, String note) {
        if (!section.equals(lastSection)) { items.add(new Item(section, section, null, () -> true, null)); lastSection = section; }
        items.add(new Item(section, label, col, applies, note));
    }
    private static Col<Project> text(Function<Project, String> g, BiConsumer<Project, String> s) {
        return new Col<Project>("", Col.Kind.TEXT, g::apply, (p, v) -> s.accept(p, (String) v));
    }
    private static Col<Project> choice(Function<Project, String> g, BiConsumer<Project, String> s, String... ch) {
        return new Col<Project>("", Col.Kind.CHOICE, g::apply, (p, v) -> s.accept(p, (String) v)).choices(ch);
    }
    private static Col<Project> date(Function<Project, Double> g, BiConsumer<Project, Double> s) {
        return new Col<Project>("", Col.Kind.DATE, g::apply, (p, v) -> s.accept(p, (Double) v));
    }
    private static Col<Project> money(Function<Project, Double> g, BiConsumer<Project, Double> s) {
        return new Col<Project>("", Col.Kind.MONEY, g::apply, (p, v) -> s.accept(p, (Double) v)).format("$#,##0.00");
    }
    private static Col<Project> num(Function<Project, Double> g, BiConsumer<Project, Double> s) {
        return new Col<Project>("", Col.Kind.NUMBER, g::apply, (p, v) -> s.accept(p, (Double) v));
    }
    private static Col<Project> pct(Function<Project, Double> g, BiConsumer<Project, Double> s) {
        return new Col<Project>("", Col.Kind.PERCENT, g::apply, (p, v) -> s.accept(p, (Double) v)).format("0.0%");
    }

    class Model extends AbstractTableModel {
        public int getRowCount() { return items.size(); }
        public int getColumnCount() { return 3; }
        public String getColumnName(int c) { return c == 0 ? "Item" : c == 1 ? "Value" : "Notes"; }
        public Object getValueAt(int r, int c) {
            Item it = items.get(r);
            if (c == 0) return it.label;
            if (it.col == null) return "";
            if (c == 2) return it.applies.getAsBoolean() ? (it.note == null ? "" : it.note) : "Does not apply to this contract type";
            return it.col.show(it.col.getter.apply(ctx.project));
        }
        public boolean isCellEditable(int r, int c) { Item it = items.get(r); return c == 1 && it.col != null && it.applies.getAsBoolean(); }
        public void setValueAt(Object v, int r, int c) {
            Item it = items.get(r);
            try {
                Object val = it.col.parse(v == null ? null : v.toString());
                if (it.col.kind == Col.Kind.CHOICE && val != null && !java.util.Arrays.asList(it.col.choices).contains(val))
                    throw new IllegalArgumentException("Pick one of: " + String.join(", ", it.col.choices));
                it.col.setter.accept(ctx.project, val);
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(SetupPanel.this, e.getMessage(), "Not saved", JOptionPane.WARNING_MESSAGE);
                return;
            }
            ctx.changed(true);
        }
    }

    @Override public void recalculated(boolean structural) { model.fireTableRowsUpdated(0, items.size() - 1); }
}
