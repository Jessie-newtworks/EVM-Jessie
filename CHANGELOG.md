# Changelog

How the EVM Tracker desktop app has changed from release to release. Newest first.
Versions follow [semantic versioning](https://semver.org/): a new minor number (0.**3**.0) adds features,
a new patch number (0.2.**1**) only fixes problems. Every release works with tracker template v7.2.

## [Unreleased]

### Security
- **Libraries updated to clear every known vulnerability.** Apache POI 5.2.5 → 5.5.1 (brings Commons Compress 1.25.0 → 1.28.0) and Log4j 2.24.3 → 2.25.6. This fixes CVE-2025-31672 (POI), CVE-2024-25710 and CVE-2024-26308 (Commons Compress), and CVE-2025-68161, CVE-2026-34477, CVE-2026-34478, CVE-2026-34479, CVE-2026-34480 and CVE-2026-49844 (Log4j). All updated libraries also run on Java 21.

### Added
- **Library licenses.** `THIRD-PARTY-NOTICES.md` lists every library in the app with its license, and `licenses` holds the full texts. Both are now inside the jar and the Windows app folder. The Windows build steps now say to use Eclipse Temurin rather than Oracle's JDK 21, whose newer updates can need a paid subscription.
- **Official Windows builds on GitHub.** Pushing a version tag such as `v0.4.0` builds and tests the Windows app on a clean GitHub computer, and keeps the zip, checksum, jar and SBOM for download. Steps in `docs/windows-app.md`.
- **Windows app with its own Java runtime.** `mvn package -P windows-app` (run on Windows with JDK 21 or newer) builds a folder with `EVM Tracker.exe` and a cut-down private Java runtime, plus a zip and its SHA-256 checksum, so computers need no Java installed. Steps in `docs/windows-app.md`.
- **Software bill of materials (SBOM).** `mvn package` now also writes `target/evm-tracker-sbom.json` and `.xml` (CycloneDX 1.6), listing every library inside the app jar with its version, license and checksums, for IT and security reviews.

### Changed
- **Only Apache libraries are left in the app.** The three from small open source projects are gone: JFreeChart, SparseBitSet and curvesapi. That also removes the only LGPL license.
  - The app now draws the Dashboard and present-mode charts itself. The data is the same and hovering still shows the values. The gridlines and date labels look slightly different, and drag-to-zoom and the chart's right-click menu (copy, save, print) are gone.
  - Exported PowerPoint charts are unchanged.
- **The app now needs Java 21 (was Java 8).** It is compiled for Java 21 LTS, which gets security fixes for years longer than Java 8 and is what current libraries are moving to. It also gives sharper windows and charts on high-resolution screens. Computers without Java 21 use the Windows app above, which brings its own Java 21. Replaced the deprecated menu-shortcut call with its current form.
- **The project is now all Java.** The two Python helper scripts are replaced by Java tools under `src/test/java/org/evmtracker/tools`:
  - `MakeSample` makes test workbooks.
  - `ExtractLayout` rebuilds the Detail and Checks screen layouts.

  Building, testing and running need only Java and Maven. Making a brand-new test workbook still needs a spreadsheet program (LibreOffice or Excel) to work out its formulas once.
- `GoldenTest` can check another folder of workbooks with `-Dgolden.dir=PATH`.

### Fixed
- **Doubled text in some trackers last saved by version 0.2.0.** If the file was first made by a script rather than Excel, 0.2.0 could leave text in a cell twice. The faster file reading below joined the two copies ("FFPFFP"), which also made the figures wrong. The text is now read once, the same as Excel shows it. Saving the tracker in this version cleans the file up.

### Faster
- **Files open about five times faster, with half the memory.** The app now reads only the eight input sheets, streamed straight from the file, and skips the calculated sheets that make up most of a tracker. The sample tracker reads in about 80 ms instead of 450 ms once the app has warmed up, and a tracker opens in a 48 MB memory budget where it needed more than 96 MB. If a file cannot be streamed, the app loads the whole workbook as before.
- **Opening and saving no longer freeze the window.** Both run in the background behind a progress note, which also blocks edits until the save is done. The log records how long each open and save took.
- **The Portfolio reads four files at a time.** A folder of 27 sample trackers loads in about 3 s instead of 13 s. Rows still appear in folder order.
- **The library filter no longer rescans the folders on every keystroke.** Folders are read in the background at start-up, on Refresh, and when one is added or removed, and the filter works on that list.
- **Faster start-up for the Windows app.** The build records the classes the app uses in a class-data archive (`evm-tracker.jsa`) during a short training run, and the app's private runtime gets one of its own. Opening the app with a tracker takes about 1.2 s instead of 1.7 s on the test machine. The README shows how to get the same with `java -jar`.

### Looks
- **Dashboard status at a glance.** A RED / AMBER / GREEN badge with the count sits beside the contract title. Thresholds are tinted chips, and favorable or unfavorable tiles get a green or red edge. Tile rows go from six to three across on narrower windows instead of being cut off. After an edit, figures update in place, so the page no longer flickers or jumps back to the top.
- **Clearer charts.** Money axes are in short form ($1.2M), and the earned-value chart has dashed lines at the data date and the PoP end. The CPI/SPI scale fits the trend instead of the wild first weeks, with a note when those run off the scale, and the band below 0.95 is shaded.
- **Native PowerPoint charts.** Exported PMO slides have real, editable PowerPoint charts instead of pictures, and present mode draws charts as sharp vector graphics.
- **Windows fit the screen.** The main window fits the screen the first time (it used to open larger than a 1366×768 laptop screen), then reopens where it was last closed. The Portfolio window also fits its screen.
- **Table polish.** Striped rows and bold headings on the tables, the data-date week outlined in blue on Baseline and Forecast, and the Weekly tab next to the Dashboard.

## [0.3.0] - 2026-12-17

Error handling and logging. When something goes wrong, the app now says so clearly and leaves a record that can be used to find the cause.

### Added
- **Log file.** The app writes a log to `%USERPROFILE%\.evm-tracker\logs\evm-tracker.log`: start-up, each file opened, saved and exported, and every error with its full details. It keeps 5 files of 2 MB each.
- **Help > Open log folder.** Opens the log folder so the files can be sent to support.
- **Safety net for unexpected errors.** An error that nothing else catches now shows a message ("Something went wrong in the app") and is written to the log, instead of being silently lost.
- **Warning when the "in use" note can't be written.** If the app can't write the `.inuse.txt` note beside a tracker (for example, the folder is read-only or still syncing), it tells you that others won't see you are editing the file. If the note stops refreshing later, the status bar says so.
- **Warning when the settings file can't be read.** If the settings file is damaged, the app now says that the folder list and backup folder were reset, instead of silently starting empty.

### Changed
- Error messages end with where the log file is. An error with no description shows its name (for example "NullPointerException") rather than "null".
- If a value you type makes the figures impossible to work out, the app keeps your value and the last good figures, and tells you so. Before, it showed a misleading "is not a number" message and could leave the figures on screen out of date.
- The Portfolio view logs each tracker it can't read, with the reason.

### Fixed
- A failed save or PowerPoint export no longer leaves a hidden `.saving` file in the folder.
- A PowerPoint export to a synced or network folder that can't replace a file in one step now falls back to a plain replace, the same way saving a tracker already did.
- "Open it now?" after an export now reports a failure instead of doing nothing.

## [0.2.1] - 2026-12-17

### Fixed
- Text edits did not save in workbooks last saved by a script or LibreOffice rather than Excel. Those files store text differently, so the old text kept showing in Excel and in the app.

## [0.2.0] - 2026-12-17

Monthly PMO review and working in a shared folder.

### Added
- **Portfolio view.** Every tracker in a folder side by side, with status, BAC, EAC, VAC, CPI, SPI, forecast finish and who is editing each one. Sort by any column and double-click a row to open it.
- **Present (F5).** Shows the review full screen: a summary slide, then a status slide and a trends slide for each contract.
- **Export to PowerPoint.** Saves the same slides as a 16:9 .pptx with editable text and chart pictures.
- **"In use" notes for shared folders.** While you edit a tracker, a small `Name.xlsx.inuse.txt` note beside it tells others who has it open. Others are offered read-only (look, present, try what-ifs) or editing anyway. The app also spots Excel's own lock on the same computer.

## [0.1.0] - 2026-12-17

First release: the v7.2 Excel tracker as a Java 8 desktop app.

### Added
- **EVM engine** that works out every figure the workbook does. It matches all 68,333 calculated cells in 10 test workbooks covering FFP, CPFF (completion and LOE) and T&M contracts with monthly, biweekly and weekly periods.
- **Reads and saves the same .xlsx files.** Only the input cells are written back, so formulas, formats and protection are untouched and Excel opens the file as before.
- **Safe save.** A dated copy goes to the backup folder before each save, and the file is written to a temporary copy first and swapped in. You're warned before saving over a file that changed since you opened it.
- **Library** of tracker folders, such as SharePoint libraries synced to this computer.
- **A tab for every sheet in the workbook:** Dashboard (with the Enclosure 4 red/amber/green thresholds), Checks, Detail, Weekly, Forecast, CR_Log, Mods, Lines, Baseline, CLINs and Setup.
- User guide (README) and design document.

[Unreleased]: https://github.com/Jessie-newtworks/evm-jessie/compare/29d5a98...main
[0.3.0]: https://github.com/Jessie-newtworks/evm-jessie/compare/2fb2d8d...29d5a98
[0.2.1]: https://github.com/Jessie-newtworks/evm-jessie/commit/2fb2d8d
[0.2.0]: https://github.com/Jessie-newtworks/evm-jessie/commit/38ae707
[0.1.0]: https://github.com/Jessie-newtworks/evm-jessie/commit/152d6bc
