package org.evmtracker.present;

import org.apache.logging.log4j.LogManager;
import org.evmtracker.calc.Engine;
import org.evmtracker.calc.Grid;
import org.evmtracker.calc.Timeline;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.model.Project;
import org.evmtracker.ui.Thresholds;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/** The headline figures of one tracker, for the portfolio table and the slides. */
public class Summary {
    public final File file;
    public final Engine engine;         // null when the file could not be read
    public final String error;
    public String contract = "", description = "", type = "", customer = "", pm = "";
    public double dataDate, contractValue, bac, ac, eac, vac, vacPct, cpi = Double.NaN, spi = Double.NaN, finish, daysLate, funds = Double.NaN;
    public boolean hasCpi, hasSpi, cp, tm, hasDaysLate;
    public List<Thresholds.Result> thresholds;
    public Thresholds.Level overall = Thresholds.Level.NA;
    public int reds, ambers;
    public boolean unsaved;

    public static Summary read(File f, LocalDate today) {
        try {
            Project p = TemplateReader.read(f);
            return new Summary(f, Engine.run(p), today);
        } catch (Exception | LinkageError ex) {
            LogManager.getLogger(Summary.class).warn("Portfolio: could not read " + f, ex);
            return new Summary(f, ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
        }
    }

    private Summary(File f, String error) { this.file = f; this.engine = null; this.error = error; }

    public Summary(File f, Engine e, LocalDate today) {
        this.file = f;
        this.engine = e;
        this.error = null;
        Project p = e.project;
        Grid d = e.detail.g;
        Timeline t = e.timeline;
        contract = s(p.contractNo).isEmpty() ? stripExt(f.getName()) : s(p.contractNo);
        description = s(p.description);
        type = s(p.contractType);
        customer = s(p.customer);
        pm = s(p.projectManager);
        cp = p.isCp();
        tm = p.isTm();
        dataDate = t.lastRep == 0 ? 0 : t.dataDate;
        contractValue = d.num("B8");
        bac = cp ? d.num("B237") : t.bac;
        ac = d.num("B33");
        eac = d.num("C261");
        vac = d.num("C263");
        vacPct = d.n("B262") == 0 ? 0 : vac / d.n("B262");
        hasCpi = ac > 0;
        hasSpi = d.num("B31") > 0;
        cpi = d.num("B39");
        spi = d.num("B40");
        finish = d.num("B65");
        hasDaysLate = d.isNum("B67");
        daysLate = d.n("B67");
        if (!p.isFfp() && d.isNum("B187")) funds = d.n("B187");
        thresholds = Thresholds.evaluate(e, today);
        for (Thresholds.Result r : thresholds) {
            if (r.level == Thresholds.Level.RED) reds++;
            else if (r.level == Thresholds.Level.AMBER) ambers++;
        }
        overall = reds > 0 ? Thresholds.Level.RED : ambers > 0 ? Thresholds.Level.AMBER : Thresholds.Level.GREEN;
    }

    public String commentary() { return at(engine.timeline.commentary); }
    public String topRisk() { return at(engine.timeline.topRisk); }
    public String milestone() { return at(engine.timeline.milestone); }
    public double milestoneDate() { int k = engine.timeline.asOf; return k > 0 ? engine.timeline.milestoneDate[k] : 0; }

    private String at(String[] a) { int k = engine.timeline.asOf; return k > 0 && a[k] != null ? a[k].trim() : ""; }
    private static String s(String v) { return v == null ? "" : v.trim(); }
    private static String stripExt(String n) { return n.toLowerCase().endsWith(".xlsx") ? n.substring(0, n.length() - 5) : n; }
}
