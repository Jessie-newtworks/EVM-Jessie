package org.evmtracker.ui;

import org.evmtracker.model.Clin;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.evmtracker.calc.Xl.blank;
import static org.evmtracker.calc.Xl.clinText;

/** The CLINs sheet: original values by contract line item. */
public class ClinsPanel extends JPanel implements ProjectContext.Listener {
    private final ListTableModel<Clin> model;

    public ClinsPanel(final ProjectContext ctx) {
        super(new BorderLayout());
        while (ctx.project.clins.size() < 10) ctx.project.clins.add(new Clin());
        List<Col<Clin>> cols = new ArrayList<Col<Clin>>();
        cols.add(new Col<Clin>("CLIN", Col.Kind.CLIN, c -> blank(c.clin) ? null : clinText(c.clin), (c, v) -> c.clin = v).width(80));
        cols.add(new Col<Clin>("Description", Col.Kind.TEXT, c -> c.description, (c, v) -> c.description = (String) v).width(220));
        cols.add(new Col<Clin>("Scope / unit", Col.Kind.TEXT, c -> c.scope, (c, v) -> c.scope = (String) v).width(120));
        cols.add(new Col<Clin>("FFP price ($)", Col.Kind.MONEY, c -> c.ffpPrice, (c, v) -> c.ffpPrice = (Double) v).format("$#,##0").width(100));
        cols.add(new Col<Clin>("Est. cost ($)", Col.Kind.MONEY, c -> c.estCost, (c, v) -> c.estCost = (Double) v).format("$#,##0").width(100));
        cols.add(new Col<Clin>("Fixed fee ($)", Col.Kind.MONEY, c -> c.fixedFee, (c, v) -> c.fixedFee = (Double) v).format("$#,##0").width(100));
        cols.add(new Col<Clin>("Ceiling ($)", Col.Kind.MONEY, c -> c.ceiling, (c, v) -> c.ceiling = (Double) v).format("$#,##0").width(100));
        cols.add(new Col<Clin>("LOE hours", Col.Kind.NUMBER, c -> c.loeHours, (c, v) -> c.loeHours = (Double) v).format("#,##0").width(80));
        cols.add(Col.<Clin>calc("Budget on Lines ($)", c -> {
            if (blank(c.clin)) return null;
            int r = ctx.project.clins.indexOf(c);
            return ctx.engine.detail.g.get("F" + (151 + r));
        }).format("$#,##0").width(120));
        model = new ListTableModel<Clin>(ctx.project.clins, cols, () -> ctx.changed(true));
        add(Tables.withButtons(Tables.table(model), Collections.<JButton>emptyList(),
                "Type the CLIN as the contract shows it (0001, 0001AA …). Changes after award go on Mods."), BorderLayout.CENTER);
        ctx.listen(this);
    }
    @Override public void recalculated(boolean structural) { model.fireTableRowsUpdated(0, model.getRowCount() - 1); }
}
