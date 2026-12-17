package org.evmtracker.ui;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tells other users of the app who is editing a tracker. Next to {@code Name.xlsx} the app keeps
 * {@code Name.xlsx.inuse.txt} while the file is open for editing, and touches it every few minutes. OneDrive
 * syncs it to everyone (it does not sync Excel's own {@code ~$} lock files, which is why the app needs its own).
 * A lock not touched for {@link #STALE_MS} is treated as left behind by a crash and ignored.
 * Sync takes a little while, so this is a courtesy, not a guarantee; the save still checks the file on disk.
 */
public final class EditLock {
    private static final Logger LOG = LogManager.getLogger(EditLock.class);
    public static final long REFRESH_MS = 3 * 60 * 1000L, STALE_MS = 15 * 60 * 1000L;
    public static final String SUFFIX = ".inuse.txt";

    public static final class Holder {
        public final String user, computer;
        public final long since, heartbeat;
        Holder(String u, String c, long s, long h) { user = u; computer = c; since = s; heartbeat = h; }
        public boolean isMe() { return user.equalsIgnoreCase(me()) && computer.equalsIgnoreCase(computer()); }
        public String describe() {
            long ago = Math.max(0, (System.currentTimeMillis() - heartbeat) / 60000);
            return user + " on " + computer + " has had it open for editing since " + new SimpleDateFormat("h:mm a 'on' M/d").format(new Date(since))
                    + " (last seen " + (ago == 0 ? "just now" : ago + " min ago") + ")";
        }
    }

    private final File xlsx, lock;
    private final long since = System.currentTimeMillis();

    private EditLock(File xlsx) { this.xlsx = xlsx; this.lock = lockFile(xlsx); }

    public static File lockFile(File xlsx) { return new File(xlsx.getParentFile(), xlsx.getName() + SUFFIX); }

    /** Excel's lock file, which exists only while Excel on this computer (or a synced folder's local Excel) has the file open. */
    public static boolean openInExcelHere(File xlsx) { return new File(xlsx.getParentFile(), "~$" + xlsx.getName()).exists(); }

    static String me() { String u = System.getProperty("user.name"); return u == null || u.isEmpty() ? "someone" : u; }
    static String computer() {
        String c = System.getenv("COMPUTERNAME");
        if (c == null || c.isEmpty()) { try { c = InetAddress.getLocalHost().getHostName(); } catch (Exception e) { c = "another computer"; } }
        return c;
    }

    /** Who else is editing the file, or null if nobody (or only this user on this computer, or the lock is stale). */
    public static Holder otherHolder(File xlsx) {
        File f = lockFile(xlsx);
        if (!f.isFile()) return null;
        Properties p = new Properties();
        try {
            InputStream in = new FileInputStream(f);
            try { p.load(in); } finally { in.close(); }
            Holder h = new Holder(p.getProperty("user", "someone"), p.getProperty("computer", "another computer"),
                    Long.parseLong(p.getProperty("since", "0")), Long.parseLong(p.getProperty("heartbeat", "0")));
            if (h.isMe() || System.currentTimeMillis() - h.heartbeat > STALE_MS) return null;
            return h;
        } catch (IOException | NumberFormatException e) {
            // Unreadable or damaged: treat the file as free (as before), but leave a trace.
            LOG.warn("Could not read the in-use marker " + f + "; treating the file as not in use", e);
            return null;
        }
    }

    /** Marks the file as being edited by this user. Returns null if the lock file could not be written. */
    public static EditLock acquire(File xlsx) {
        EditLock l = new EditLock(xlsx);
        return l.touch() ? l : null;
    }

    public boolean touch() {
        Properties p = new Properties();
        p.setProperty("user", me());
        p.setProperty("computer", computer());
        p.setProperty("since", String.valueOf(since));
        p.setProperty("heartbeat", String.valueOf(System.currentTimeMillis()));
        p.setProperty("file", xlsx.getName());
        try {
            OutputStream out = new FileOutputStream(lock);
            try { p.store(out, "Contract Performance Tracker app: this file is open for editing. Safe to delete if nobody is."); } finally { out.close(); }
            return true;
        } catch (IOException e) {
            LOG.warn("Could not write the in-use marker " + lock, e);
            return false;
        }
    }

    /** Removes the lock if it is still ours (someone may have taken the file over). */
    public void release() {
        Holder other = otherHolder(xlsx);
        if (other == null && lock.exists() && !lock.delete()) LOG.warn("Could not remove the in-use marker {}", lock);
    }
}
