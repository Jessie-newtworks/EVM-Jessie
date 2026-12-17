package org.evmtracker.ui;

import org.evmtracker.calc.Timeline;
import org.evmtracker.model.Clin;
import org.evmtracker.model.Line;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.evmtracker.calc.Xl.blank;
import static org.evmtracker.calc.Xl.clinText;

/** The Lines sheet: what the project is budgeted and tracked by. */
public class LinesPanel extends JPanel implements ProjectContext.Listener {
    private final ProjectContext ctx;
    private final ListTableModel<Line> model;

    public LinesPanel(final ProjectContext ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        List<Col<Line>> cols = new ArrayList<Col<Line>>();
        cols.add(Col.<Line>calc("#", l -> (double) (ctx.project.lines.indexOf(l) + 1)).width(32));
        cols.add(new Col<Line>("Charge code / line", Col.Kind.TEXT, l -> l.code, (l, v) -> l.code = (String) v).width(140));
        cols.add(new Col<Line>("Description", Col.Kind.TEXT, l -> l.description, (l, v) -> l.description = (String) v).width(200));
        cols.add(new Col<Line>("CLIN", Col.Kind.CLIN, l -> blank(l.clin) ? null : clinText(l.clin), (l, v) -> l.clin = v).choices(this::clins).width(70));
        cols.add(new Col<Line>("Cost type", Col.Kind.CHOICE, l -> l.costType, (l, v) -> l.costType = (String) v).choices(this::costTypes).width(90));
        cols.add(new Col<Line>("Earned by", Col.Kind.CHOICE, l -> l.earnedBy, (l, v) -> l.earnedBy = (String) v)
                .choices("Units", "Percent", "Level of effort", "Risk").width(105));
        cols.add(new Col<Line>("Total units", Col.Kind.NUMBER, l -> l.totalUnits, (l, v) -> l.totalUnits = (Double) v).width(70));
        cols.add(new Col<Line>("Baseline start", Col.Kind.DATE, l -> l.baselineStart, (l, v) -> l.baselineStart = (Double) v).width(90));
        cols.add(new Col<Line>("Baseline finish", Col.Kind.DATE, l -> l.baselineFinish, (l, v) -> l.baselineFinish = (Double) v).width(90));
        cols.add(new Col<Line>("Initial hours", Col.Kind.NUMBER, l -> l.initialHours, (l, v) -> l.initialHours = (Double) v).format("#,##0").width(80));
        cols.add(new Col<Line>("Initial budget ($)", Col.Kind.MONEY, l -> l.initialBudget, (l, v) -> l.initialBudget = (Double) v).format("$#,##0").width(100));
        cols.add(new Col<Line>("Growth hours", Col.Kind.NUMBER, l -> l.growthHours, (l, v) -> l.growthHours = (Double) v).format("#,##0").width(80));
        cols.add(new Col<Line>("Growth ($)", Col.Kind.MONEY, l -> l.growthBudget, (l, v) -> l.growthBudget = (Double) v).format("$#,##0").width(90));
        cols.add(Col.<Line>calc("Budget hours", l -> t().budgetHours[i(l)]).format("#,##0").width(80));
        cols.add(Col.<Line>calc("Budget ($)", l -> t().budget[i(l)]).format("$#,##0").width(100));
        cols.add(new Col<Line>("Fee % override", Col.Kind.PERCENT, l -> l.feeOverride, (l, v) -> l.feeOverride = (Double) v).width(80));
        cols.add(Col.<Line>calc("Fee % used", l -> t().fee[i(l)]).format("0.0%").width(70));
        cols.add(new Col<Line>("Notes · basis of a risk", Col.Kind.TEXT, l -> l.notes, (l, v) -> l.notes = (String) v).width(220));
        cols.add(Col.<Line>calc("Row check", l -> t().rowCheck[i(l)]).width(190));
        model = new ListTableModel<Line>(ctx.project.lines, cols, () -> ctx.changed(true));
        JTable table = Tables.table(model);
        add(Tables.withButtons(table, Collections.<JButton>emptyList(),
                "One row per charge code and cost type (and CLIN). Budget = initial + growth. A Risk line carries no budget: type its amount on Forecast."), BorderLayout.CENTER);
        ctx.listen(this);
    }
    private Timeline t() { return ctx.engine.timeline; }
    private int i(Line l) { return ctx.project.lines.indexOf(l); }
    private String[] clins() {
        List<String> out = new ArrayList<String>();
        for (Clin c : ctx.project.clins) if (!blank(c.clin)) out.add(clinText(c.clin));
        return out.toArray(new String[0]);
    }
    private String[] costTypes() {
        List<String> out = new ArrayList<String>();
        for (String s : ctx.project.costTypeName) if (!blank(s)) out.add(s);
        return out.toArray(new String[0]);
    }
    @Override public void recalculated(boolean structural) { model.fireTableRowsUpdated(0, model.getRowCount() - 1); }
}
