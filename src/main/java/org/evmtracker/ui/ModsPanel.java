package org.evmtracker.ui;

import org.evmtracker.model.Clin;
import org.evmtracker.model.ConditionReport;
import org.evmtracker.model.Mod;
import org.evmtracker.model.Project;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.evmtracker.calc.Xl.blank;
import static org.evmtracker.calc.Xl.clinText;

/** Mods and CR_Log: list screens with rows that can be added and removed. */
public final class ModsPanel {
    private ModsPanel() {}

    static String[] clins(ProjectContext ctx) {
        List<String> out = new ArrayList<String>();
        for (Clin c : ctx.project.clins) if (!blank(c.clin)) out.add(clinText(c.clin));
        return out.toArray(new String[0]);
    }

    public static JPanel mods(final ProjectContext ctx) {
        List<Col<Mod>> cols = new ArrayList<Col<Mod>>();
        cols.add(new Col<Mod>("Date", Col.Kind.DATE, m -> m.date, (m, v) -> m.date = (Double) v).width(90));
        cols.add(new Col<Mod>("Mod / ACRN / ref", Col.Kind.TEXT, m -> m.ref, (m, v) -> m.ref = (String) v).width(110));
        cols.add(new Col<Mod>("Type", Col.Kind.CHOICE, m -> m.type, (m, v) -> m.type = (String) v).choices(Mod.TYPES).width(230));
        cols.add(new Col<Mod>("CLIN", Col.Kind.CLIN, m -> blank(m.clin) ? null : clinText(m.clin), (m, v) -> m.clin = v).choices(() -> clins(ctx)).width(70));
        cols.add(new Col<Mod>("Amount ($ or hours)", Col.Kind.MONEY, m -> m.amount, (m, v) -> m.amount = (Double) v).format("#,##0.00").width(120));
        cols.add(new Col<Mod>("Related CR #", Col.Kind.TEXT, m -> m.crNo, (m, v) -> m.crNo = (String) v).width(90));
        cols.add(new Col<Mod>("Notes", Col.Kind.TEXT, m -> m.notes, (m, v) -> m.notes = (String) v).width(300));
        return listPanel(ctx, ctx.project.mods, cols, Mod::new, Project.MAX_MODS,
                "One row per funding action or modification. Amounts count from their date. Cost-plus: a cost increase awarded with fee is two rows with the same Mod ref.");
    }

    public static JPanel crs(final ProjectContext ctx) {
        List<Col<ConditionReport>> cols = new ArrayList<Col<ConditionReport>>();
        cols.add(new Col<ConditionReport>("CR #", Col.Kind.TEXT, c -> c.crNo, (c, v) -> c.crNo = (String) v).width(70));
        cols.add(new Col<ConditionReport>("Date identified", Col.Kind.DATE, c -> c.identified, (c, v) -> c.identified = (Double) v).width(90));
        cols.add(new Col<ConditionReport>("Ship / unit", Col.Kind.TEXT, c -> c.unit, (c, v) -> c.unit = (String) v).width(80));
        cols.add(new Col<ConditionReport>("CLIN", Col.Kind.CLIN, c -> blank(c.clin) ? null : clinText(c.clin), (c, v) -> c.clin = v).choices(() -> clins(ctx)).width(60));
        cols.add(new Col<ConditionReport>("Charge code / line", Col.Kind.CHOICE, c -> c.code, (c, v) -> c.code = (String) v).choices(() -> codes(ctx)).width(130));
        cols.add(new Col<ConditionReport>("Description", Col.Kind.TEXT, c -> c.description, (c, v) -> c.description = (String) v).width(200));
        cols.add(new Col<ConditionReport>("Tag", Col.Kind.CHOICE, c -> c.tag, (c, v) -> c.tag = (String) v).choices(ConditionReport.TAGS).width(140));
        cols.add(new Col<ConditionReport>("Estimate ($)", Col.Kind.MONEY, c -> c.estimate, (c, v) -> c.estimate = (Double) v).format("$#,##0").width(90));
        cols.add(new Col<ConditionReport>("Status", Col.Kind.CHOICE, c -> c.status, (c, v) -> c.status = (String) v).choices(ConditionReport.STATUSES).width(120));
        cols.add(new Col<ConditionReport>("RCC / REA #", Col.Kind.TEXT, c -> c.rccNo, (c, v) -> c.rccNo = (String) v).width(80));
        cols.add(new Col<ConditionReport>("Date submitted", Col.Kind.DATE, c -> c.submitted, (c, v) -> c.submitted = (Double) v).width(90));
        cols.add(new Col<ConditionReport>("Mod #", Col.Kind.TEXT, c -> c.modNo, (c, v) -> c.modNo = (String) v).width(70));
        cols.add(new Col<ConditionReport>("Approved ($)", Col.Kind.MONEY, c -> c.approvedAmount, (c, v) -> c.approvedAmount = (Double) v).format("$#,##0").width(90));
        cols.add(new Col<ConditionReport>("Date approved", Col.Kind.DATE, c -> c.approved, (c, v) -> c.approved = (Double) v).width(90));
        cols.add(new Col<ConditionReport>("Date rejected / withdrawn", Col.Kind.DATE, c -> c.rejected, (c, v) -> c.rejected = (Double) v).width(110));
        cols.add(new Col<ConditionReport>("Notes", Col.Kind.TEXT, c -> c.notes, (c, v) -> c.notes = (String) v).width(200));
        cols.add(Col.<ConditionReport>calc("Days open", c -> {
            if (blank(c.crNo) || c.identified == null) return null;
            double end = c.approved != null ? c.approved : c.rejected != null ? c.rejected : ctx.engine.timeline.dataDate;
            return end - c.identified;
        }).format("#,##0").width(70));
        return listPanel(ctx, ctx.project.crs, cols, ConditionReport::new, Project.MAX_CRS,
                "Project Manager: CR #, dates, estimate.  Contracts: status, submittal, approval or rejection with dates.");
    }

    static String[] codes(ProjectContext ctx) {
        List<String> out = new ArrayList<String>();
        for (org.evmtracker.model.Line l : ctx.project.lines) if (l.isNamed() && !out.contains(l.code)) out.add(l.code);
        return out.toArray(new String[0]);
    }

    static <T> JPanel listPanel(final ProjectContext ctx, final List<T> rows, List<Col<T>> cols,
                                final java.util.function.Supplier<T> factory, final int max, String note) {
        final ListTableModel<T> model = new ListTableModel<T>(rows, cols, ctx::changed);
        final JTable table = Tables.table(model);
        JButton add = new JButton("Add row");
        add.addActionListener(e -> {
            if (rows.size() >= max) { JOptionPane.showMessageDialog(table, "The workbook holds " + max + " rows here."); return; }
            rows.add(factory.get());
            model.fireTableDataChanged();
            ctx.changed();
            int r = rows.size() - 1;
            table.changeSelection(r, 0, false, false);
        });
        JButton del = new JButton("Delete selected rows");
        del.addActionListener(e -> {
            int[] sel = table.getSelectedRows();
            if (sel.length == 0) return;
            if (JOptionPane.showConfirmDialog(table, "Delete " + sel.length + " row(s)? This changes the file when you save.",
                    "Delete rows", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            Arrays.sort(sel);
            for (int i = sel.length - 1; i >= 0; i--) rows.remove(sel[i]);
            model.fireTableDataChanged();
            ctx.changed();
        });
        ctx.listen(s -> model.fireTableRowsUpdated(0, Math.max(0, model.getRowCount() - 1)));
        List<JButton> b = new ArrayList<JButton>();
        b.add(add); b.add(del);
        return Tables.withButtons(table, b, note);
    }
}
