package org.evmtracker.ui;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Where the tracker files live, kept in {@code ~/.evm-tracker/settings.properties}. A folder is usually the
 * project's SharePoint library synced to this computer (OneDrive), for example
 * {@code C:\Users\name\Company\PMO - Trackers\03_Tracker}.
 */
public class AppSettings {
    public final File home = new File(System.getProperty("user.home"), ".evm-tracker");
    private final File file = new File(home, "settings.properties");
    public final List<File> folders = new ArrayList<File>();
    public File backupDir = new File(home, "backups");
    public String lastFile;
    /** The main window's last position and size (null until the app has been closed once), and whether it was maximized. */
    public java.awt.Rectangle windowBounds;
    public boolean windowMaximized;
    /** Set when the settings file exists but could not be read, so the app can tell the user. */
    public String loadProblem;
    private static final Logger LOG = LogManager.getLogger(AppSettings.class);

    public static AppSettings load() {
        AppSettings s = new AppSettings();
        Properties p = new Properties();
        if (s.file.isFile()) {
            try {
                InputStream in = new FileInputStream(s.file);
                try { p.load(in); } finally { in.close(); }
            } catch (IOException | IllegalArgumentException e) {
                LOG.warn("Could not read " + s.file + "; starting with default settings", e);
                s.loadProblem = "The app could not read its settings file, so your folder list and backup folder are back to the defaults.\n"
                        + ErrorReporter.describe(e) + "\n\nAdd your folders again; the settings are saved when you do.";
            }
        }
        for (int i = 0; ; i++) {
            String f = p.getProperty("folder." + i);
            if (f == null) break;
            s.folders.add(new File(f));
        }
        if (p.getProperty("backupDir") != null) s.backupDir = new File(p.getProperty("backupDir"));
        s.lastFile = p.getProperty("lastFile");
        String wb = p.getProperty("window.bounds");
        if (wb != null) {
            try {
                String[] v = wb.split(",");
                s.windowBounds = new java.awt.Rectangle(Integer.parseInt(v[0].trim()), Integer.parseInt(v[1].trim()),
                        Integer.parseInt(v[2].trim()), Integer.parseInt(v[3].trim()));
            } catch (RuntimeException e) {
                LOG.warn("Ignoring the saved window position '{}'", wb);
            }
        }
        s.windowMaximized = "true".equals(p.getProperty("window.maximized"));
        return s;
    }

    public void save() throws IOException {
        if (!home.isDirectory() && !home.mkdirs()) throw new IOException("Cannot create " + home);
        Properties p = new Properties();
        for (int i = 0; i < folders.size(); i++) p.setProperty("folder." + i, folders.get(i).getAbsolutePath());
        p.setProperty("backupDir", backupDir.getAbsolutePath());
        if (lastFile != null) p.setProperty("lastFile", lastFile);
        if (windowBounds != null)
            p.setProperty("window.bounds", windowBounds.x + "," + windowBounds.y + "," + windowBounds.width + "," + windowBounds.height);
        p.setProperty("window.maximized", String.valueOf(windowMaximized));
        OutputStream out = new FileOutputStream(file);
        try { p.store(out, "Contract Performance Tracker (desktop) settings"); } finally { out.close(); }
    }
}
