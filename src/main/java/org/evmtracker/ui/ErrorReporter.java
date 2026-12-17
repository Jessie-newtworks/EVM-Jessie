package org.evmtracker.ui;

import java.awt.Component;
import java.awt.Desktop;
import java.io.File;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * One place for errors the user should hear about: writes the full details to the log file and shows a short,
 * plain message. Also catches anything nobody else caught (a bug on a screen, a timer that failed), so an
 * unexpected error is never silently lost.
 */
public final class ErrorReporter {
    private static final Logger LOG = LogManager.getLogger(ErrorReporter.class);
    /** Where log4j2.xml writes the log. Keep in step with that file. */
    public static final File LOG_DIR = new File(System.getProperty("evmtracker.logdir",
            new File(new File(System.getProperty("user.home"), ".evm-tracker"), "logs").getPath()));

    private static volatile Component parent;
    private static boolean showing;
    private static String lastShown;
    private static long lastShownAt;

    private ErrorReporter() {}

    /** Catches every uncaught error, on the screen (Swing) thread and on background threads. */
    public static void install(Component owner) {
        parent = owner;
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> unexpected(t, e));
    }

    static void unexpected(Thread t, Throwable e) {
        LOG.error("Unexpected error on thread " + t.getName(), e);
        if (e instanceof VirtualMachineError && !(e instanceof OutOfMemoryError)) return;
        show("Something went wrong in the app.\n\n" + describe(e)
                + "\n\nYour file has not been saved since the last time you saved it. If the figures on screen look wrong,"
                + "\nuse File > Reload from disk.", "Unexpected error");
    }

    /** Logs the error with its stack trace and tells the user what failed. */
    public static void error(Component owner, String what, Throwable e) {
        LOG.error(what.replace('\n', ' '), e);
        show(owner, what + "\n\n" + describe(e), "Problem", JOptionPane.ERROR_MESSAGE);
    }

    /** Logs a warning and shows it to the user. */
    public static void warn(Component owner, String message, String title) { warn(owner, message, title, null); }

    /** Logs a warning, with the cause's stack trace when there is one, and shows it to the user. */
    public static void warn(Component owner, String message, String title, Throwable cause) {
        LOG.warn(message.replace('\n', ' '), cause);
        show(owner, message, title, JOptionPane.WARNING_MESSAGE);
    }

    /** "IOException: Access is denied", or just the error's name when it carries no message. */
    public static String describe(Throwable e) {
        String m = e.getMessage();
        String name = e.getClass().getSimpleName();
        return m == null || m.trim().isEmpty() ? name : name + ": " + m;
    }

    public static String logHint() {
        return "Details are in the log file in " + LOG_DIR + " (Help > Open log folder).";
    }

    public static void openLogFolder(Component owner) {
        try {
            if (!LOG_DIR.isDirectory() && !LOG_DIR.mkdirs()) throw new java.io.IOException("Cannot create " + LOG_DIR);
            Desktop.getDesktop().open(LOG_DIR);
        } catch (Exception | LinkageError e) {
            LOG.warn("Could not open the log folder " + LOG_DIR, e);
            JOptionPane.showMessageDialog(owner, "The log files are in\n" + LOG_DIR, "Log folder", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private static void show(String message, String title) { show(parent, message, title, JOptionPane.ERROR_MESSAGE); }

    /**
     * Shows one dialog at a time, and not the same message twice within a few seconds, so an error that repeats
     * (for example while a table repaints) cannot bury the user in dialogs.
     */
    private static void show(Component owner, String message, String title, int type) {
        if (java.awt.GraphicsEnvironment.isHeadless()) return;
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> show(owner, message, title, type));
            return;
        }
        long now = System.currentTimeMillis();
        if (showing || (message.equals(lastShown) && now - lastShownAt < 5000)) return;
        showing = true;
        lastShown = message;
        try {
            String text = type == JOptionPane.ERROR_MESSAGE ? message + "\n\n" + logHint() : message;
            JOptionPane.showMessageDialog(owner, text, title, type);
        } catch (RuntimeException dialogFailed) {
            LOG.error("Could not show the error dialog", dialogFailed);
        } finally {
            showing = false;
            lastShownAt = System.currentTimeMillis();
        }
    }
}
