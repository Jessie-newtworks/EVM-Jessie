# EVM Tracker desktop app: user guide

This guide covers the current code on `main`, which works with Contract Performance Tracker template v7.2. **Help → About** still shows version 0.3.0, because nothing has been released since. What has changed since then is under Unreleased in [CHANGELOG.md](CHANGELOG.md).

## What it is

The app is a Java 21 desktop program that opens and saves the same v7.2 tracker workbooks you keep in SharePoint. The .xlsx file stays the record. The app reads the input cells, recalculates everything in Java, and writes only the input cells back. It never writes over a formula, so the workbook still opens and works in Excel as before.

## Running it

There is no ready-made download in this repository. Build the app from the source first: `mvn package` makes the jar in `target`, and `mvn package -P windows-app` makes the Windows app.

To run the jar:

1. You need Java 21 or newer (a JRE is enough).
2. Copy `evm-tracker-0.3.0-all.jar` anywhere you like.
3. Double-click it, or run `java -jar evm-tracker-0.3.0-all.jar`. Starts are about a third faster with
   `java -XX:+AutoCreateSharedArchive -XX:SharedArchiveFile=evm-tracker.jsa -jar evm-tracker-0.3.0-all.jar`: the first run
   writes `evm-tracker.jsa` beside the jar and later runs use it. The Windows app ([docs/windows-app.md](docs/windows-app.md)) does this already.

On computers without Java 21, use the Windows app instead: a folder with `EVM Tracker.exe` and its own private Java runtime, built with `mvn package -P windows-app`. See [docs/windows-app.md](docs/windows-app.md) for building, installing and updating it.

## Pointing it at SharePoint

The app works on files, not on SharePoint web links. Sync the SharePoint library with OneDrive ("Sync" or "Add shortcut to My files"), so the folder shows up on your PC, for example `C:\Users\you\<Org>\PMO - Documents\03_Tracker`. Files stay inside your GCC High tenant, because OneDrive moves them and the app only touches the local copy.

- The **Add folder…** button above the file list adds a synced folder to the tree on the left. You can add several folders. The app remembers them in `%USERPROFILE%\.evm-tracker\settings.properties`.
- The tree lists the .xlsx files up to 4 folders deep. It skips Excel lock files (`~$…`). Type in the filter box to narrow the list.
- Double-click a file to open it. The app reopens the last file the next time it starts.

## Several people, one folder

While you have a tracker open for editing, the app keeps a small note beside it, `Name.xlsx.inuse.txt`, that says who you are and on which computer. OneDrive syncs it to everyone. The note is removed when you close the file or open another one.

- If someone else has the file open in the app, you're asked to **open it read-only** (the default) or **for editing anyway**.
- Read-only means you can look, present and try what-ifs, but you can't save. A yellow bar says who has the file. Use **File → Reload from disk** when they're done.
- If the app also finds Excel's own lock on your computer, it offers the same choice.
- A note that hasn't been refreshed for 15 minutes (for example after a crash) is ignored. You can delete a leftover note safely.
- The note is a courtesy, not a hard lock. Sync can take a minute, and the app can't see someone editing the workbook directly in Excel or Excel Online. For that case the existing check still applies: the app warns you before saving over a file that changed since you opened it.

## Monthly PMO review

- **Portfolio view.** Select a folder in the library and click **Portfolio of the selected folder (PMO review)…**, or use **PMO review → Portfolio of a folder…**. You get every tracker in the folder side by side, with:
  - status (the worst of the Enclosure 4 thresholds, plus how many measures are at that level);
  - BAC, EAC and VAC with the reserve;
  - CPI, SPI and the forecast finish;
  - who is editing each tracker.

  Click a column header to sort, and double-click a row to open that tracker. The figures come from each file as it was last saved.
- **Present (F5).** Shows the review full screen on the monitor the app is on.
  - **Right**, **Space** or a click moves forward. **Left** or a right-click moves back. **Esc** ends the show.
  - From the portfolio window, the deck is a summary slide followed by two slides per contract, in the order the table shows. Sort by **Status** to put the reds first.
  - **PMO review → Present this contract** shows only the open tracker, including any unsaved what-ifs. A slide with unsaved changes says so in its footer.
- **Export to PowerPoint.** Saves the same slides as a 16:9 .pptx file with editable text and native PowerPoint charts (restyle them, or see their numbers with Edit Data), so you can add or change slides before the meeting. It's offered from the portfolio window and from the **PMO review** menu.
- **What's on the slides:**
  - Status slide: headline figures, the thresholds marked red, amber or green, and the PM's commentary, top risk and next milestone from the Weekly sheet for the data date.
  - Trends slide: the earned value chart and the CPI/SPI chart.

## Screens

The tabs follow the workbook, except that Weekly sits next to the Dashboard because it is the screen used every week: Dashboard, Weekly, Checks, Detail, Forecast, CR_Log, Mods, Lines, Baseline, CLINs and Setup.

- Blue cells are inputs you can edit. Gray cells are calculated.
- Every edit recalculates the whole tracker right away.
- The Dashboard shows the Enclosure 4 thresholds (CPI, SPI, VAC, LOC/LOF and others) as red, amber or green.
- Point at a line on a Dashboard chart to see its date and value. To copy or print a chart, export the slides to PowerPoint.
- Checks and Detail are laid out like the sheets in the workbook.

## Saving and backups

- **Save (Ctrl+S)** first copies the current file to the backup folder, named with the date and time. The default backup folder is `%USERPROFILE%\.evm-tracker\backups`; change it with **File → Backup folder…**. The app then writes a temporary file and swaps it in, so a failed save never leaves a half-written workbook.
- If someone else changed the file since you opened it, the app warns you before it saves. **File → Reload from disk** discards your edits and reads the file again.
- If the save fails, the file is usually open in Excel. Close it there and save again.
- The app warns you if the file's template version isn't v7.2.

## When something goes wrong

- Error messages say what failed and what to try, for example closing the file in Excel.
- The app keeps a log in `%USERPROFILE%\.evm-tracker\logs\evm-tracker.log`, with the full details of every error. **Help → Open log folder** opens it. Send that file along when you report a problem.
- What changed in each version is in [CHANGELOG.md](CHANGELOG.md).

## Things to know

- **Cached values in the file.** After the app saves, the workbook's stored formula results are out of date until someone opens the file in Excel. The app tells Excel to recalculate on open. Until that happens, the SharePoint preview and anything that reads the stored values (Power BI, for example) show the old numbers.
- **How accuracy was checked.** Ten test workbooks were filled with made-up data, covering all four contract types, monthly, biweekly and weekly periods, no fee, no reserve, LOF and output basis. LibreOffice recalculated each one. The app's results match all 68,333 calculated cells compared in each file. LibreOffice was the reference, not Excel, so a spot check of one real tracker against Excel is still worth doing.
- **Not built yet:** period lock/issue, the file log, and MS Project import from the procedure.
- **Keep exported decks in SharePoint.** They hold the same contract data as the trackers.

## Licenses

The libraries in the app are free for commercial use. [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) lists each one with its license, and says what to include if the app is ever given to someone outside the company. The full texts are in [licenses](licenses). Both are also inside the jar and the Windows app folder.

## For developers

- Source: this repository (Maven project). Run `mvn package` to build the jar and run the tests, with JDK 21 or newer. The same build writes a CycloneDX software bill of materials to `target/evm-tracker-sbom.json` (and `.xml`) listing every bundled library, its version, license and checksums.
- Official builds for IT are made on GitHub from a version tag. The steps are in [docs/windows-app.md](docs/windows-app.md).
- Packages: `model` (inputs), `calc` (the engine, which matches the workbook cell for cell), `io` (POI reader and writer), `present` (the slides, drawn once for both the screen and PowerPoint), `ui` (Swing).
- `GoldenTest` compares the engine against the recalculated workbooks in `src/test/resources/golden`. Building and testing need only Java and Maven.
- The project is all Java. Two developer tools live with the tests, in `src/test/java/org/evmtracker/tools`. Neither is part of the app or the jar.
  - `MakeSample` fills a copy of the template with made-up data to make a new test workbook:
    `mvn -q test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.evmtracker.tools.MakeSample -Dexec.args="TEMPLATE.xlsx OUT.xlsx FFP"`
  - `ExtractLayout` rebuilds the Detail and Checks screen layouts in `src/main/resources/layout` when the template changes.
- To add a new golden file, open the `MakeSample` output in a spreadsheet program so it works out the formulas, then save it into `src/test/resources/golden`. The files here were recalculated with LibreOffice (`soffice --headless --calc --convert-to xlsx`). Excel works too. This is needed only to make new test files, never to build, test or run the app.
