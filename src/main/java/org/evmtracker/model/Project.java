package org.evmtracker.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a person types into the Contract Performance Tracker (template v7.2).
 * <p>
 * Field names follow the workbook: each field notes the sheet and cell it comes from.
 * Numbers are {@code Double} with {@code null} meaning "blank cell"; dates are Excel date
 * serials (1900 system) so that date arithmetic matches the workbook exactly.
 * Week-indexed arrays have {@link #PERIODS}+1 slots: index 0 is the start column, 1..265 the periods.
 */
public class Project {
    public static final int PERIODS = 265;
    public static final int MAX_LINES = 40;
    public static final int MAX_CLINS = 10;
    public static final int MAX_MODS = 100;
    public static final int MAX_CRS = 200;
    public static final int COST_TYPES = 8;
    public static final int RESERVE_YEARS = 7;

    // ---- Setup: contract ----
    public String contractType = "FFP";          // B7
    public String contractNo;                     // B8
    public String customer;                       // B9
    public String description;                    // B10
    public Double popStart;                       // B11
    public Double popEnd;                         // B12
    public String incrementallyFunded;            // B13 (Y/N)
    public Double ffpPrice;                       // B14
    public Double estCost;                        // B15
    public Double fixedFee;                       // B16
    public Double ceiling;                        // B17
    public Double loeHours;                       // B18
    public String ffpRevenueMethod = "Cost-to-cost"; // B19
    // ---- Setup: project ----
    public String program;                        // B21
    public String projectManager;                 // B22
    public String projectStatus = "Active";       // B23
    public Double defaultRate;                    // B24
    public Double baselineApproved;               // B25
    public String hoursBasis = "To date";         // B27
    public String costBasis = "To date";          // B28
    public String unitsBasis = "To date";         // B29
    // ---- Setup: calendar ----
    public String frequency = "Weekly";           // B31
    public String weekEndingDay = "Friday";       // B32
    public Double firstEndOverride;               // B33
    // ---- Setup: limitation of cost / funds ----
    public Double notifyThreshold;                // B35
    public Double lookAheadDays;                  // B36
    public Double burnLookbackDays = 60.0;        // B37
    public String includeFeeInFundsTest = "Y";    // B38
    public Double underrunTrigger = 0.1;          // B39
    // ---- Setup: view and checks ----
    public Double viewAsOfPeriod;                 // B41
    public Double checkCostJump = 0.05;           // B42
    public Double checkStaleWindow = 3.0;         // B43
    // ---- Setup: cost types (B46:C53) ----
    public final String[] costTypeName = new String[COST_TYPES];
    public final Double[] costTypeFee = new Double[COST_TYPES];
    // ---- Setup: management reserve ----
    public Double reserveFactor;                  // B55
    public String fiscalYearStartMonth = "January"; // B56
    public final Double[] escalation = new Double[RESERVE_YEARS]; // B58:B64
    public String reserveOnOdc;                   // B85
    public String reserveOnCommitments;           // B86
    public String reserveOnFee;                   // B87
    public String templateVersion = "7.2";        // B82

    public final List<Clin> clins = new ArrayList<Clin>();
    /** Always {@link #MAX_LINES} entries, in sheet order; an unused row has a blank code. */
    public final List<Line> lines = new ArrayList<Line>();
    public final List<Mod> mods = new ArrayList<Mod>();
    public final List<Mod> parkedMods = new ArrayList<Mod>();
    public final List<ConditionReport> crs = new ArrayList<ConditionReport>();

    // ---- Weekly: project level, by period (index 1..265) ----
    public final String[] closeWeek = new String[PERIODS + 1];          // row 8
    public final String[] preliminary = new String[PERIODS + 1];        // row 9
    public final Double[] openCommitments = new Double[PERIODS + 1];    // row 181
    public final Double[] financeEac = new Double[PERIODS + 1];         // row 182
    public final Double[] billedLabor = new Double[PERIODS + 1];        // row 183
    public final Double[] forecastFinish = new Double[PERIODS + 1];     // row 270
    public final String[] topRisk = new String[PERIODS + 1];            // row 271
    public final String[] nextMilestone = new String[PERIODS + 1];      // row 272
    public final Double[] nextMilestoneDate = new Double[PERIODS + 1];  // row 273
    public final String[] commentary = new String[PERIODS + 1];         // row 274

    public Project() {
        for (int i = 0; i < MAX_LINES; i++) lines.add(new Line());
    }

    public boolean isFfp() { return "FFP".equals(contractType); }
    public boolean isLoe() { return "CPFF-LOE".equals(contractType); }
    public boolean isCp() { return "CPFF-LOE".equals(contractType) || "CPFF-Completion".equals(contractType); }
    public boolean isTm() { return "T&M".equals(contractType); }
    /** Setup B77: Limitation of Funds applies. */
    public boolean isLof() { return !isFfp() && "Y".equals(incrementallyFunded); }
}
