package org.evmtracker.model;

/** One row of the Lines sheet (rows 6-45) plus that line's rows on Baseline, Weekly and Forecast. */
public class Line {
    public String code;          // B  charge code / line
    public String description;   // C
    public Object clin;          // D  as typed: text or number
    public String costType;      // E
    public String earnedBy;      // F  Units / Percent / Level of effort / Risk
    public Double totalUnits;    // G
    public Double baselineStart; // H
    public Double baselineFinish;// I
    public Double initialHours;  // J
    public Double initialBudget; // K
    public Double growthHours;   // L
    public Double growthBudget;  // M
    public Double feeOverride;   // P
    public String notes;         // R

    public final Double[] baseline = new Double[Project.PERIODS + 1]; // Baseline row
    public final Double[] hours = new Double[Project.PERIODS + 1];    // Weekly hours block
    public final Double[] cost = new Double[Project.PERIODS + 1];     // Weekly cost block
    public final Double[] progress = new Double[Project.PERIODS + 1]; // Weekly production block
    public final Double[] toGo = new Double[Project.PERIODS + 1];     // Forecast to-go row
    public Double rateOverride;  // Forecast E
    public Double typedEtc;      // Forecast F  (typed ETC, or a Risk line's amount)

    public boolean isNamed() { return code != null && !code.isEmpty(); }
    public boolean isRisk() { return "Risk".equals(earnedBy); }
}
