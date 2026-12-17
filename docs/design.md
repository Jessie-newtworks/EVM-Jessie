# Contract Performance Tracker v7.2 → Java 8: workbook analysis and proposed design

Source: `12.16.26_Contract_Performance_Tracker_v7.2_TEMPLATE.xlsx` (blank template, no sample data).
Prepared 12/17/2026.

## 1. What the workbook is

A weekly earned-value tracker for one contract or task order (not a certified EVMS). It supports four contract types (FFP, CPFF-LOE, CPFF-Completion, T&M), and the type switches which inputs and rules apply. Everything is standard Excel formulas (no macros). There are 14 sheets and about 60 named ranges, with fixed capacity limits: 40 lines, 265 periods (about 5 years of weeks), 10 CLINs, 100 mods, 200 CRs, 8 cost types and 7 reserve years.

## 2. Sheets

| Sheet | Role | Who types |
|---|---|---|
| **Setup** | Contract type and award values (price, est. cost, fixed fee, ceiling, LOE hours), PoP dates, entry bases (hours/cost/units typed "to date" or "this week"), calendar (weekly/biweekly/monthly, week-ending day), Limitation of Cost/Funds thresholds, check thresholds, "view as of period", up to 8 cost types with fee %, management reserve factor, FY start month, escalation factor per year, reserve scope flags | Contracts, PM, FA |
| **CLINs** | Up to 10 CLINs with FFP price, est. cost, fee, ceiling, LOE hours | Contracts |
| **Lines** | Up to 40 tracked lines: charge code, CLIN, cost type, *Earned by* (Units / Percent / Level of effort / Risk), total units, baseline start/finish, initial and growth hours and $, fee % override, notes | PM |
| **Mods** | Funding allotments, price/cost/ceiling increases, no-fee cost increases, fee increases, LOE hour increases, PoP extensions (dated; "in force" = dated on or before data date) | Contracts |
| **CR_Log** | Condition reports: estimate, status, submitted/approved/rejected dates and amounts, tag (info / cost impact / cost impact no fee) | PM + Contracts |
| **Baseline** | Planned hours or $ per line per period (optional; blank = straight line) | PM |
| **Weekly** | Per period: hours, cost, units/% per line; project-level open commitments, Finance booked EAC, T&M billed labor, close-week and preliminary flags, PM outlook text | FA, Production, PM |
| **Forecast** | Per line: $/hr override, typed ETC or risk amount, to-go hours/$ per future period | PM |
| **Timeline** | The calculation engine: to-date series, earned %, planned %, project totals per period | (formulas) |
| **Detail** | All the reported numbers at the data date (≈440 rows, sections listed below) | (formulas) |
| **Dashboard** | KPI tiles plus 7 charts | (formulas) |
| **ChartData** | Series for the charts | (formulas) |
| **Checks** | About 60 data-quality checks (LOOK / Info) | (formulas) |
| **README** | Roles, color legend, weekly routine, formula definitions, version log | n/a |

## 3. The calculations

**Calendar.** Period 1 ends on the first week-ending day on or after the PoP start (or month end if Monthly, or an override). Later periods step by 7 or 14 days, or month ends. The *data date* is the latest period with anything typed on Weekly, unless "view as of period #" looks back.

**To-date series (per line, per period).** If typed "to date", a blank cell carries the prior value forward. If typed "this week", a blank counts as zero and entries accumulate. The same rule applies to hours, cost and units. Open commitments, Finance EAC, billed value, forecast finish and narrative fields carry forward the last typed value.

**Planned % (per line).** If a Baseline row is typed, it is cumulative plan ÷ plan total. Otherwise it is a straight line from baseline start (default PoP start) to finish (default PoP end). Risk lines are never planned.

**Earned % (per line), capped at 100%.** Units lines earn units ÷ total units. Percent lines earn the typed fraction. Level-of-effort lines earn their planned %. Risk lines never earn.

**Core EVM.**
- Line budget = initial + growth (Risk = 0); BAC = Σ budgets
- PV = Σ budget × planned %; EV = Σ budget × earned %; AC = Σ cost to date
- CV = EV − AC, SV = EV − PV, CPI = EV/AC, SPI = EV/PV
- Hours CPI/SPI = earned hours ÷ actual or planned hours
- TCPI = (BAC − EV)/(BAC − AC); EAC at CPI = BAC/CPI (reference only)

**Estimate for uncommitted work (per line), first rule that applies:**
1. to-go periods typed on Forecast after the data date (× $/hr on hours lines; the rate is the override, else actual $/actual hrs, else budget rate, else the Setup default)
2. a typed ETC
3. budget left = budget × (1 − earned %), which is flagged as "nobody has forecast it"

**Outlook.**
- ETC = open commitments + Σ uncommitted
- EAC = AC + ETC + management reserve; VAC = BAC − EAC
- Priced risk = Σ Risk-line amounts; EAC with risk = EAC + priced risk
- Compared against the Finance booked EAC

**Management reserve.** Computed separately for labor (lines with hours), ODC (other lines plus open commitments) and fee (cost-plus only). For each component, Σ over fiscal years of (amount × that year's escalation factor) × the reserve factor. It is *accrued* on posted amounts and *estimated* on amounts to go, with to-go placed in years by the forecast curve and commitments spread evenly to the forecast finish. Every estimate is shown both with and without the reserve.

**Contract position.** Initial value depends on type (FFP price / est. cost + fixed fee / T&M ceiling). Current value = initial + all logged mods. Value in force = mods dated ≤ data date. Funds allotted, unfunded balance, LOE hours in force.

**Revenue, fee and profit (by contract type).**
- FFP: cost-to-cost (AC ÷ Finance EAC × price) or output (EV ÷ BAC × price).
- CPFF: fee to date = Σ line fee % × AC, capped at the fixed fee. Completion pays the full fixed fee at completion. LOE scales the fee by hours ÷ LOE, capped.
- T&M: billed labor + non-labor × (1 + handling %), capped at the ceiling.
- Profit at completion with and without the reserve, at risk, and at Finance EAC.

**Limitation of Cost/Funds (cost-type and T&M).** The default threshold is 75% (85% of ceiling for T&M) and the look-ahead is 60 days (30 for T&M). Look-ahead spend = max(recent burn rate × window, forecast for the window). The output is a NOTIFY flag, the projected threshold date, the notice-due date, an overrun/underrun test, and funds required.

**Growth (CR_Log).** Identified / submitted / approved / rejected, and pending split into "ours to submit" and "with customer", with and without fee.

**Roll-ups on Detail.** By line, by cost type, by CLIN (with funds test), by charge code, by CLIN × cost type, reserve by year and by line, CPFF cost + reserve + fee view, and profit/fee percentages.

## 4. Proposed Java 8 design

A class diagram of the code as built (v0.2.1) is in [`uml/evm-tracker-class-diagram.svg`](uml/evm-tracker-class-diagram.svg); its PlantUML source is [`uml/evm-tracker-class-diagram.puml`](uml/evm-tracker-class-diagram.puml). Regenerate with `java -jar plantuml.jar -tsvg docs/uml/evm-tracker-class-diagram.puml` (and again with `-tpng` for the PNG); PlantUML needs Graphviz installed.

**Build.** Maven, Java 8 target (`maven.compiler.source/target 1.8`). Money is `BigDecimal`, dates are `java.time.LocalDate`.

> **As built (Dec 17):** the app is one Maven module (packages `model`, `calc`, `io`, `ui`) and the engine uses `double` with Excel date serials, the same arithmetic Excel uses, so results match the workbook cell for cell. The .xlsx file stays the record; there are no JSON project files. See the README.

```
evm-tracker/
  evm-core/        domain model + calculation engine (no UI, no I/O dependencies)
  evm-io/          Excel import/export of the v7.2 template (Apache POI), JSON project files
  evm-app/         the user-facing app (desktop / web / CLI: your choice)
```

**Domain (evm-core `model`).**
- `Contract`: `ContractType` enum and award values
- `ProjectSettings`: entry bases, calendar, thresholds, as-of override
- `CostType`: name and fee %
- `Clin`
- `Line`: `EarnedBy` enum, initial/growth hours and $, dates, fee override
- `Mod`: `ModType` enum
- `ConditionReport`: `CrStatus` and `CrTag` enums
- `ReserveSettings`: factor, FY start month, escalation by year, scope flags
- `BaselinePlan` (line → period → qty), `WeeklyEntry` (line × period: hours, cost, progress), `ProjectWeek` (commitments, Finance EAC, billed, flags, outlook), `LineForecast` (rate override, typed ETC/risk, to-go by period)
- `Project`: the aggregate root holding all of the above

**Engine (evm-core `calc`), one class per workbook area so each number can be traced back to a sheet.**
- `PeriodCalendar`: period ends, data date, fiscal year of a period
- `TimelineCalculator`: to-date series, planned %, earned %, per-period PV/EV/AC/CPI/SPI
- `ForecastCalculator`: estimate-source rule, $/hr, to-go curve, commitment spread
- `ManagementReserveCalculator`: by component, year and line
- `ContractPositionCalculator`: initial / current / in-force values from Mods
- `FeeRevenueCalculator`: strategy per contract type (`FfpRules`, `CpffCompletionRules`, `CpffLoeRules`, `TmRules`)
- `FundsTestCalculator`: Limitation of Cost/Funds
- `GrowthCalculator`: CR roll-up
- `RollupService`: by line, cost type, CLIN, charge code, CLIN × cost type
- `ChecksEngine`: each of the ~60 checks as a small `Check` implementation returning LOOK/Info plus detail
- `EvmSnapshot`: an immutable result object holding everything the Dashboard and Detail show

The engine is a pure function `Project → EvmSnapshot`, so it is easy to test and drives any UI.

**Fidelity testing.** Fill copies of the template with sample projects (one per contract type), let LibreOffice recalculate them (available here), then run JUnit tests that import the same inputs and assert the engine matches Detail, Timeline and Checks cell by cell. This is how we prove the Java numbers equal the spreadsheet's.

**What the app removes or keeps.** It drops the fixed limits (40 lines, 265 periods, etc.) and the protection/tint conventions, which become role-based input screens and validation. Excel import/export of the v7.2 layout is kept so existing files can be loaded and results handed back to Finance.

## 5. What the procedure and desk cards add

These come from the procedure (DRAFT, aligned to v7.1) and do not appear in the workbook itself:

- **Hosting and handling.** Tracker files are proprietary and stay in an approved SharePoint library in the company's GCC High environment. A web app would have to be hosted inside that boundary and approved under the System Security Plan. A desktop app that reads and writes the .xlsx in that library fits today's controls with no new hosting.
- **The .xlsx is the record.** Issued period copies (`<TaskOrder>_Tracker_<YYYY-MM>_P<nn>_v<n>.xlsx`), baseline copies and PDF briefs are the records kept for six years. The app should therefore export the exact v7.2 layout and a Dashboard PDF, not only its own format.
- **Period issue and locking.** Weeks in an issued period are not revised; corrections are re-issued as v2, v3, and so on. The app can enforce this with an "issue period" action that freezes those weeks and records a snapshot.
- **File log.** Baseline approval, budget changes for contract actions, booked EAC changes and issues are logged. This maps to an audit log in the app.
- **Management thresholds (Enclosure 4).** Amber and red triggers for CPI, SPI, VAC %, TCPI, funds %, days to threshold, growth %, margin, funds required, data-date age and template version, plus PM "explain/act" signals. The workbook does not color these, so the app can add a red/amber/green status as a new `ThresholdEvaluator` with values the PMO can edit.
- **Microsoft Project (optional, Enclosure 10).** It supplies baseline dates and the weekly plan, physical % complete, and remaining work by week. This could be a later import (MPXJ reads .mpp on Java 8).

## 6. Open questions

1. **App type** (asked separately): desktop (JavaFX or Swing), web (Spring Boot 2.7, the last line that supports Java 8, plus a browser UI), or CLI/library. For a web app, can IT host it inside GCC High?
2. **Repository**: is there an existing GitHub repo, or should one be created? Nothing is pushed until you say.
3. **Storage**: a single project file (JSON, or the .xlsx itself) vs. a database (H2/SQLite, needed for multi-user web).
4. **Users**: single user on one machine, or several roles (Contracts, FA, Production, PM) editing the same project?
