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

    public static AppSettings load() {
        AppSettings s = new AppSettings();
        Properties p = new Properties();
        if (s.file.isFile()) {
            try {
                InputStream in = new FileInputStream(s.file);
                try { p.load(in); } finally { in.close(); }
            } catch (IOException ignored) { }
        }
        for (int i = 0; ; i++) {
            String f = p.getProperty("folder." + i);
            if (f == null) break;
            s.folders.add(new File(f));
        }
        if (p.getProperty("backupDir") != null) s.backupDir = new File(p.getProperty("backupDir"));
        s.lastFile = p.getProperty("lastFile");
        return s;
    }

    public void save() throws IOException {
        if (!home.isDirectory() && !home.mkdirs()) throw new IOException("Cannot create " + home);
        Properties p = new Properties();
        for (int i = 0; i < folders.size(); i++) p.setProperty("folder." + i, folders.get(i).getAbsolutePath());
        p.setProperty("backupDir", backupDir.getAbsolutePath());
        if (lastFile != null) p.setProperty("lastFile", lastFile);
        OutputStream out = new FileOutputStream(file);
        try { p.store(out, "Contract Performance Tracker (desktop) settings"); } finally { out.close(); }
    }
}
