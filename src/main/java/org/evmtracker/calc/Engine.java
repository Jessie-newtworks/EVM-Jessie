package org.evmtracker.calc;

import org.evmtracker.model.Project;

/** Works out every figure of the tracker for one project: Timeline, Forecast, Detail and Checks. */
public class Engine {
    public final Project project;
    public final Timeline timeline;
    public final Forecast forecast;
    public final Detail detail;
    public final Checks checks;

    public Engine(Project p) {
        project = p;
        timeline = new Timeline(p);
        forecast = new Forecast(p, timeline);
        detail = new Detail(p, timeline, forecast);
        checks = new Checks(p, timeline, forecast, detail);
    }

    public static Engine run(Project p) { return new Engine(p); }
}
