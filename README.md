# EVM Tracker desktop app: user guide

Version 0.1.0, built Dec 17, 2026. It works with Contract Performance Tracker template v7.2.

## What it is

The app is a Java 8 desktop program that opens and saves the same v7.2 tracker workbooks you keep in SharePoint. The .xlsx file stays the record. The app reads the input cells, recalculates everything in Java, and writes only the input cells back. It never writes over a formula, so the workbook still opens and works in Excel as before.

## Running it

1. You need Java 8 or newer (a JRE is enough).
2. Copy `evm-tracker-0.1.0-all.jar` anywhere you like.
3. Double-click it, or run `java -jar evm-tracker-0.1.0-all.jar`.

## Pointing it at SharePoint

The app works on files, not on SharePoint web links. Sync the SharePoint library with OneDrive ("Sync" or "Add shortcut to My files"), so the folder shows up on your PC, for example `C:\Users\you\<Org>\PMO - Documents\03_Tracker`. Files stay inside your GCC High tenant, because OneDrive moves them and the app only touches the local copy.

- The **Add folder…** button above the file list adds a synced folder to the tree on the left. You can add several folders. The app remembers them in `%USERPROFILE%\.evm-tracker\settings.properties`.
- The tree lists the .xlsx files up to 4 folders deep. It skips Excel lock files (`~$…`). Type in the filter box to narrow the list.
- Double-click a file to open it. The app reopens the last file the next time it starts.

## Screens

The tabs follow the workbook: Dashboard, Checks, Detail, Weekly, Forecast, CR_Log, Mods, Lines, Baseline, CLINs and Setup.

- Blue cells are inputs you can edit. Gray cells are calculated.
- Every edit recalculates the whole tracker right away.
- The Dashboard shows the Enclosure 4 thresholds (CPI, SPI, VAC, LOC/LOF and others) as red, amber or green.
- Checks and Detail are laid out like the sheets in the workbook.

## Saving and backups

- **Save (Ctrl+S)** first copies the current file to the backup folder, named with the date and time. The default backup folder is `%USERPROFILE%\.evm-tracker\backups`; change it with **File → Backup folder…**. The app then writes a temporary file and swaps it in, so a failed save never leaves a half-written workbook.
- If someone else changed the file since you opened it, the app warns you before it saves. **File → Reload from disk** discards your edits and reads the file again.
- If the save fails, the file is usually open in Excel. Close it there and save again.
- The app warns you if the file's template version isn't v7.2.

## Things to know

- **Cached values in the file.** After the app saves, the workbook's stored formula results are out of date until someone opens the file in Excel. The app tells Excel to recalculate on open. Until that happens, the SharePoint preview and anything that reads the stored values (Power BI, for example) show the old numbers.
- **How accuracy was checked.** I filled 10 test workbooks covering all four contract types, monthly, biweekly and weekly periods, no fee, no reserve, LOF and output basis. LibreOffice recalculated each one. The app's results match all 68,333 calculated cells in each file. LibreOffice was the reference, not Excel, so a spot check of one real tracker against Excel is still worth doing.
- **Not built yet:** period lock/issue, the file log, and MS Project import from the procedure.

## For developers

- Source: this repository (Maven project). Run `mvn package` to build the jar and run the tests, with JDK 8 or newer.
- Packages: `model` (inputs), `calc` (the engine, which matches the workbook cell for cell), `io` (POI reader and writer), `ui` (Swing).
- `GoldenTest` compares the engine against the recalculated workbooks in `src/test/resources/golden`. `tools/make_sample.py` builds new test workbooks from the template.
