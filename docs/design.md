# Contract Performance Tracker v7.2 in Java: workbook analysis and design

Source: `12.16.26_Contract_Performance_Tracker_v7.2_TEMPLATE.xlsx` (blank template, no sample data).
Prepared 12/17/2026. Brought up to date with the code on 12/23/2026.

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

## 4. How the app is built

A class diagram is in [`uml/evm-tracker-class-diagram.svg`](uml/evm-tracker-class-diagram.svg); its PlantUML source is [`uml/evm-tracker-class-diagram.puml`](uml/evm-tracker-class-diagram.puml). Regenerate it with `java -DPLANTUML_LIMIT_SIZE=8192 -jar plantuml.jar -tsvg docs/uml/evm-tracker-class-diagram.puml` (and again with `-tpng` for the PNG); PlantUML needs Graphviz installed.

The app is a Java 21 Swing desktop program in one Maven module. The .xlsx file stays the record; there is no database and no file format of its own.

| Package | What it does | Main classes |
|---|---|---|
| `model` | The inputs typed into the workbook | `Project`, `Line`, `Clin`, `Mod`, `ConditionReport` |
| `calc` | The calculation engine. One class per workbook area, so each number can be traced back to a sheet | `Engine`, `Timeline`, `Forecast`, `Detail`, `Checks`, `SheetViews` |
| `io` | Reads and writes the workbook with Apache POI | `TemplateReader`, `StreamingSheets`, `TemplateWriter` |
| `present` | The PMO review slides, drawn once for both the screen and PowerPoint | `Summary`, `Deck`, `PresentWindow`, `PptxExport` |
| `ui` | The windows, tabs and charts | `TrackerApp`, `ProjectPanel`, `DashboardPanel`, `PortfolioWindow`, `LineChart`, `Thresholds`, `EditLock` |

**Engine.** `Engine.run(Project)` turns the inputs into every calculated figure and touches no files or screens, so it is easy to test. It uses `double` and Excel date serials, the same arithmetic Excel uses, so its results match the workbook cell for cell.

**Reading.** Only the eight input sheets are read, streamed straight from the file. The calculated sheets, which make up most of a tracker, are skipped. If a file can't be streamed, the whole workbook is loaded instead.

**Writing.** Only input cells are written back, never a formula. The app backs up the file, writes a temporary copy and swaps it in, and tells Excel to recalculate on open.

**Charts.** The app draws its own charts with Java 2D (`LineChart`). The PowerPoint export makes native, editable charts from the same data.

**Libraries.** Only Apache libraries ship in the app; [THIRD-PARTY-NOTICES.md](../THIRD-PARTY-NOTICES.md) lists them. The class `com.zaxxer.sparsebits.SparseBitSet` is the app's own code. It carries that name because POI looks for it.

**Capacity.** The workbook's limits still apply (40 lines, 265 periods, 10 CLINs, 100 mods, 200 CRs), because the app saves into the same sheets.

**Checking the math.** `GoldenTest` runs the engine on 10 test workbooks that LibreOffice recalculated, and compares 68,333 cells in each across Detail, Checks, Lines, Baseline, Forecast, Timeline and Setup.

### What depends on the template's layout

When the base workbook changes, these need review:

- `TemplateReader` and `TemplateWriter`: the cell addresses of every input.
- The `calc` package: the formulas and the cell addresses it reports against.
- `src/main/resources/layout`: the Detail and Checks screens. Rebuild them with the `ExtractLayout` tool.
- `Thresholds.CURRENT_TEMPLATE`: the version the app expects, and warns about when a file differs.
- The test workbooks in `src/test/resources/golden` and the samples. Make new ones with the `MakeSample` tool.

### Other documents to revisit

- **Desk cards (12.08.26):** they assume that only Excel is used, so they need an update to cover the app. They are left as they are for now, because they are expected to be overtaken by events (OBE) once development is complete.

## 5. What the procedure and desk cards ask for

These come from the procedure (DRAFT, aligned to v7.1) and are not in the workbook itself.

| Requirement | In the app |
|---|---|
| Files stay in the approved SharePoint library in the GCC High environment | Yes. The app opens the synced copy, and nothing is hosted elsewhere |
| The .xlsx is the record | Yes. The app saves into the same workbook |
| Management thresholds (Enclosure 4) as red, amber and green | Yes, on the Dashboard, in the Portfolio and on the slides. The values are fixed in the code (`Thresholds`) |
| Dashboard PDF for the brief | No. The app exports PowerPoint slides; use Excel for the Dashboard PDF |
| Period issue and locking (issued weeks are not revised; corrections are re-issued) | Not built. Done by hand, as the procedure describes |
| File log of baseline approvals, budget changes and issues | Not built. Kept by hand |
| Microsoft Project import (optional, Enclosure 10) | Not built |
