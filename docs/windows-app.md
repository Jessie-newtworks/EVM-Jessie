# Windows app with its own Java runtime

The EVM Tracker can be shipped as a folder holding `EVM Tracker.exe` and a private Java runtime, so the
computers that run it need no Java installed. The runtime is used only by the app: it is not added to the
system path and other programs can't use it.

The build makes this folder with two tools that come with the JDK:

1. `jlink` builds a cut-down Java runtime with only the modules the app uses (about 60 MB instead of the full JDK).
2. A short training run of the app records the classes it uses in a class-data archive, `evm-tracker.jsa`, which
   makes each start about a third faster.
3. `jpackage` puts the app jar, the archive and that runtime in one folder, with a Windows launcher, `EVM Tracker.exe`.

The app itself is the same `evm-tracker-<version>-all.jar`, compiled for Java 21. The bundled runtime comes from
the JDK that runs the build, so that JDK must be 21 or newer.

## 1. Build it (once per release, on a Windows computer)

`jpackage` can only build for the system it runs on, so build the Windows app on Windows.

**Needs:**

- Windows 10 or 11, 64-bit
- A JDK, version 21 (LTS) or newer. Use [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21&os=windows), which is free for commercial use. Use the latest update, since it becomes the app's runtime.
  Don't build with Oracle's own JDK 21: its updates from October 2026 on are under [a license that can need a paid subscription](https://blogs.oracle.com/java/jdk-21-approaches-end-of-permissive-license) for business use.
- [Apache Maven](https://maven.apache.org/download.cgi) 3.9 or newer
- No admin rights and no extra tools (such as WiX) are needed to build the folder

**Steps:**

1. Open a Command Prompt in the project folder and check the tools:

   ```
   java -version
   mvn -v
   ```

   Both must report the JDK you want to bundle (21 or newer). If not, set `JAVA_HOME` to that JDK.

2. Build, test and package:

   ```
   mvn clean package -P windows-app
   ```

3. The results are in `target\jpackage\`:

   | File | What it is |
   | --- | --- |
   | `EVM Tracker\` | The app folder. `EVM Tracker.exe` is the launcher |
   | `EVM-Tracker-<version>-app.zip` | The same folder, zipped, for hand-off |
   | `EVM-Tracker-<version>-app.zip.sha256` | SHA-256 checksum of the zip |

   The SBOM is in `target\evm-tracker-sbom.json` as usual. The bundled runtime's Java version and modules are listed in
   `EVM Tracker\runtime\release`.

   During the build the app window opens by itself for a few seconds: that is the training run (step 2 above). It
   opens a sample tracker, saves a copy in a temporary folder, exports slides and closes. Build from a normal desktop
   session so it can open; if it cannot, the build still finishes, and the app makes `evm-tracker.jsa` itself the first
   time it runs, wherever its folder is writable.

4. Check it: double-click `target\jpackage\EVM Tracker\EVM Tracker.exe`, open a tracker file and save it.

   The library licenses are in `EVM Tracker\app\THIRD-PARTY-NOTICES.md` and `EVM Tracker\app\licenses`, and the Java
   runtime's are in `EVM Tracker\runtime\legal`. Leave them in place.

## 2. Hand it to IT

Send IT the zip, its `.sha256` checksum, the SBOM (`evm-tracker-sbom.json`) and the CHANGELOG entry. IT checks the
checksum with:

```
certutil -hashfile EVM-Tracker-<version>-app.zip SHA256
```

The launcher is not code-signed, so Windows SmartScreen may warn the first time it runs. If the company signs software,
sign `EVM Tracker.exe` with its certificate (`signtool sign ...`) before zipping, or have IT do it.

## 3. Install and run (on each computer)

1. Unzip so that the folder sits at, for example, `C:\Program Files\EVM Tracker\` (IT, for all users) or
   `%LOCALAPPDATA%\Programs\EVM Tracker\` (a single user, no admin rights needed).
2. Run `EVM Tracker.exe`. A Start menu or desktop shortcut to it can be added by IT or by the user.

Keep the folder whole: the launcher needs the `app` and `runtime` folders beside it.

Settings, backups and logs stay in `%USERPROFILE%\.evm-tracker\`, outside the app folder, exactly as with the jar.

## 4. Update

1. Build the new version as in step 1. Use the latest JDK update each time, so the bundled runtime gets Java's
   security fixes. Oracle and the OpenJDK builds publish these every quarter (January, April, July and October).
2. Replace the whole `EVM Tracker` folder with the new one. Users' settings, backups and logs are not touched.
3. To roll back, put the previous folder back.

## Optional: a Windows installer (.msi)

The folder is enough for most rollouts. If IT prefers an installer with Start menu entries and an uninstaller,
`jpackage` can make an `.msi` from the folder. This needs the [WiX Toolset](https://wixtoolset.org/) installed on the
build computer (WiX 3 for JDK 21):

```
jpackage --type msi --app-image "target\jpackage\EVM Tracker" --name "EVM Tracker" --app-version <version> ^
  --win-menu --win-shortcut --win-per-user-install --dest target\jpackage
```

Leave out `--win-per-user-install` for a machine-wide install, which needs admin rights.

## When the app gains a dependency

The runtime holds only the Java modules listed in the `windows-app` profile in `pom.xml` (`app.modules`). If a new
library needs another module, the app will fail to start or will fail when it uses that library. Re-check the list
after changing dependencies:

```
jdeps --multi-release 21 --ignore-missing-deps --print-module-deps target\evm-tracker-<version>-all.jar
```

Then update `app.modules` to match.
