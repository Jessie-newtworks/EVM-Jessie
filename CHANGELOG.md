# Changelog

How the EVM Tracker desktop app has changed from release to release. Newest first.
Versions follow [semantic versioning](https://semver.org/): a new minor number (0.**3**.0) adds features,
a new patch number (0.2.**1**) only fixes problems. Every release works with tracker template v7.2.

## [Unreleased]

### Security
- **Libraries updated to clear every known vulnerability.** Apache POI 5.2.5 → 5.5.1 (brings Commons Compress 1.25.0 → 1.28.0), Log4j 2.24.3 → 2.25.6 and JFreeChart 1.5.4 → 1.5.6. This fixes CVE-2025-31672 (POI), CVE-2024-25710 and CVE-2024-26308 (Commons Compress), and CVE-2025-68161, CVE-2026-34477, CVE-2026-34478, CVE-2026-34479, CVE-2026-34480 and CVE-2026-49844 (Log4j). All updated libraries also run on Java 21.

### Added
- **Windows app with its own Java runtime.** `mvn package -P windows-app` (run on Windows with JDK 21 or newer) builds a folder with `EVM Tracker.exe` and a cut-down private Java runtime, plus a zip and its SHA-256 checksum, so computers need no Java installed. Steps in `docs/windows-app.md`.
- **Software bill of materials (SBOM).** `mvn package` now also writes `target/evm-tracker-sbom.json` and `.xml` (CycloneDX 1.6), listing every library inside the app jar with its version, license and checksums, for IT and security reviews.

### Changed
- **The app now needs Java 21 (was Java 8).** It is compiled for Java 21 LTS, which gets security fixes for years longer than Java 8 and is what current libraries are moving to. It also gives sharper windows and charts on high-resolution screens. Computers without Java 21 use the Windows app above, which brings its own Java 21. Replaced the deprecated menu-shortcut call with its current form.
- **The project is now all Java.** The two Python helper scripts are replaced by Java tools under `src/test/java/org/evmtracker/tools`:
  - `MakeSample` makes test workbooks.
  - `ExtractLayout` rebuilds the Detail and Checks screen layouts.

  Building, testing and running need only Java and Maven. Making a brand-new test workbook still needs a spreadsheet program (LibreOffice or Excel) to work out its formulas once.
- `GoldenTest` can check another folder of workbooks with `-Dgolden.dir=PATH`.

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

[0.3.0]: https://github.com/Jessie-newtworks/evm-jessie/compare/2fb2d8d...DEV
[0.2.1]: https://github.com/Jessie-newtworks/evm-jessie/commit/2fb2d8d
[0.2.0]: https://github.com/Jessie-newtworks/evm-jessie/commit/38ae707
[0.1.0]: https://github.com/Jessie-newtworks/evm-jessie/commit/152d6bc
