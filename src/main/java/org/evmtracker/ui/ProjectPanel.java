package org.evmtracker.ui;

import javax.swing.*;
import java.awt.*;

/** All the screens of one open tracker file. */
public class ProjectPanel extends JPanel {
    public final ProjectContext ctx;
    private final SheetGridPanel detail, checks;

    public ProjectPanel(final ProjectContext ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Dashboard", new DashboardPanel(ctx));
        // Weekly sits next to the Dashboard: it is the screen used every week
        tabs.addTab("Weekly", new WeeklyPanel(ctx));
        checks = new SheetGridPanel("Checks", null);
        detail = new SheetGridPanel("Detail", r -> hiddenDetailRow(r));
        tabs.addTab("Checks", checks);
        tabs.addTab("Detail", detail);
        tabs.addTab("Forecast", new PeriodGridPanel(ctx, PeriodGridPanel.Mode.FORECAST));
        tabs.addTab("CR_Log", ModsPanel.crs(ctx));
        tabs.addTab("Mods", ModsPanel.mods(ctx));
        tabs.addTab("Lines", new LinesPanel(ctx));
        tabs.addTab("Baseline", new PeriodGridPanel(ctx, PeriodGridPanel.Mode.BASELINE));
        tabs.addTab("CLINs", new ClinsPanel(ctx));
        tabs.addTab("Setup", new SetupPanel(ctx));
        tabs.setToolTipTextAt(0, "Read Checks first, then the Dashboard");
        add(tabs, BorderLayout.CENTER);
        ctx.listen(s -> refreshSheets());
        refreshSheets();
    }

    private void refreshSheets() {
        detail.show(ctx.engine.detail.g);
        checks.show(ctx.engine.checks.g);
    }

    /** Spare line, CLIN, code and reserve rows with nothing in them are left out of the Detail view. */
    private boolean hiddenDetailRow(int r) {
        org.evmtracker.calc.Grid g = ctx.engine.detail.g;
        boolean lineBlock = (r >= 92 && r <= 131) || (r >= 151 && r <= 160) || (r >= 322 && r <= 361) || (r >= 366 && r <= 405) || (r >= 137 && r <= 144);
        if (lineBlock) return "".equals(g.get("A" + r)) || g.get("A" + r) == null;
        if (r >= 278 && r <= 317) return !ctx.project.lines.get(r - 278).isNamed();
        return false;
    }
}
