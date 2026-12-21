package org.evmtracker.ui;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.io.TemplateWriter;
import org.evmtracker.model.Project;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;

/** The desktop app: a library of tracker files on the left, the open file on the right. */
public class TrackerApp extends JFrame {
    public static final String VERSION = "0.3.0";
    private static final Logger LOG = LogManager.getLogger(TrackerApp.class);
    private final AppSettings settings = AppSettings.load();
    private final JPanel right = new JPanel(new BorderLayout());
    private final JLabel status = new JLabel(" ");
    private ProjectPanel current;
    private final JMenuItem saveItem = new JMenuItem("Save");
    private final JLabel banner = new JLabel();
    private final Timer lockTimer = new Timer((int) EditLock.REFRESH_MS, e -> touchLock());
    private LibraryPanel library;
    private final BusyCover busy = new BusyCover();

    public TrackerApp() {
        super("Contract Performance Tracker");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { whenSafeToDiscard(TrackerApp.this::exitApp); }
        });
        LibraryPanel lib = new LibraryPanel(settings, this::open, this::portfolio);
        library = lib;
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lib, right);
                lib.setMinimumSize(new Dimension(180, 0));
        right.add(welcome(), BorderLayout.CENTER);
        getContentPane().add(split, BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        getContentPane().add(status, BorderLayout.SOUTH);
        setJMenuBar(menus());
        setGlassPane(busy);
        placeWindow();
        split.setDividerLocation(Math.max(200, Math.min(300, getWidth() / 5)));
    }

    /** Reopens where it was last closed, or fits the screen the first time (laptop screens can be smaller than 1500×950). */
    private void placeWindow() {
        Rectangle b = settings.windowBounds;
        Rectangle screen = Screens.usable(null);
        if (b != null && Screens.onSomeScreen(b)) {
            setBounds(b.x, b.y, Math.min(b.width, Math.max(screen.width, 800)), Math.min(b.height, Math.max(screen.height, 600)));
        } else {
            Screens.fit(this, 1500, 950, 0.94, null);
        }
        if (settings.windowMaximized) setExtendedState(getExtendedState() | MAXIMIZED_BOTH);
        setMinimumSize(new Dimension(Math.min(900, screen.width), Math.min(600, screen.height)));
    }

    private void rememberWindow() {
        settings.windowMaximized = (getExtendedState() & MAXIMIZED_BOTH) == MAXIMIZED_BOTH;
        if (!settings.windowMaximized) settings.windowBounds = getBounds();
        try { settings.save(); } catch (IOException ex) { LOG.warn("Could not remember the window position", ex); }
    }

    private JComponent welcome() {
        JLabel l = new JLabel("<html><div style='padding:30px;width:520px'><h2>Contract Performance Tracker</h2>"
                + "<p>Add the folder that holds your tracker files (for example the project's SharePoint library synced to this computer), "
                + "then double-click a file to open it. You can also use <b>File &gt; Open</b>.</p><br>"
                + "<p>The app reads the v7.2 workbook, works out every figure the workbook does, and saves what you type back into the same file. "
                + "Formulas, formats and protection in the file are left as they are, so Excel still opens it normally.</p>"
                + "<br><p>Before each save, a copy of the file is kept in " + settings.backupDir + ".</p></div></html>");
        l.setVerticalAlignment(SwingConstants.TOP);
        return l;
    }

    private JMenuBar menus() {
        JMenuBar mb = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem open = new JMenuItem("Open…");
        open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        open.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(settings.folders.isEmpty() ? null : settings.folders.get(0));
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Tracker workbooks (*.xlsx)", "xlsx"));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) open(fc.getSelectedFile());
        });
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        saveItem.addActionListener(e -> save());
        JMenuItem reload = new JMenuItem("Reload from disk");
        reload.addActionListener(e -> { if (current != null) { File f = current.ctx.file; whenSafeToDiscard(() -> openNow(f)); } });
        JMenuItem backups = new JMenuItem("Backup folder…");
        backups.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(settings.backupDir);
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                settings.backupDir = fc.getSelectedFile();
                try { settings.save(); } catch (IOException ex) { error("Could not save settings", ex); }
            }
        });
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> whenSafeToDiscard(this::exitApp));
        file.add(open); file.add(saveItem); file.add(reload); file.addSeparator(); file.add(backups); file.addSeparator(); file.add(exit);
        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Contract Performance Tracker (desktop) " + VERSION + "\nWorks with tracker template v7.2.\nJava " + System.getProperty("java.version")));
        JMenuItem logs = new JMenuItem("Open log folder");
        logs.addActionListener(e -> ErrorReporter.openLogFolder(this));
        help.add(about); help.add(logs);
        JMenu pmo = new JMenu("PMO review");
        JMenuItem present = new JMenuItem("Present this contract");
        present.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        present.addActionListener(e -> { if (current != null) org.evmtracker.present.PresentWindow.show(this, org.evmtracker.present.Deck.forContract(summary())); });
        JMenuItem exp = new JMenuItem("Export this contract to PowerPoint…");
        exp.addActionListener(e -> exportCurrent());
        JMenuItem port = new JMenuItem("Portfolio of a folder…");
        port.addActionListener(e -> {
            File start = library.selectedFolder();
            if (start == null) {
                JFileChooser fc = new JFileChooser(settings.folders.isEmpty() ? null : settings.folders.get(0));
                fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                fc.setDialogTitle("Folder of trackers to review");
                if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
                start = fc.getSelectedFile();
            }
            portfolio(start);
        });
        pmo.add(port); pmo.addSeparator(); pmo.add(present); pmo.add(exp);
        mb.add(file); mb.add(pmo); mb.add(help);
        return mb;
    }

    /** Opens a tracker, first offering to save unsaved changes to the one open now. */
    void open(File f) {
        if (busy.isBusy()) return;
        whenSafeToDiscard(() -> openNow(f));
    }

    /**
     * Opens a tracker without asking about unsaved changes. The file is read and calculated on a background
     * thread, with the window covered by a progress note, so the app stays responsive on slow or synced folders.
     */
    private void openNow(File f) {
        if (busy.isBusy()) return;
        boolean same = current != null && current.ctx.file.equals(f);
        String why = null;
        EditLock.Holder h = EditLock.otherHolder(f);
        if (h != null) why = h.describe() + ".";
        else if (EditLock.openInExcelHere(f)) why = "Excel on this computer has the file open, so the app could not save it until Excel closes it.";
        boolean ro = false;
        if (why != null) {
            Object[] opts = {"Open read-only", "Open for editing anyway", "Cancel"};
            int a = JOptionPane.showOptionDialog(this, "<html><body style='width:420px'>" + f.getName() + ": " + why
                    + "<br><br><b>Read-only</b> lets you look, present and try what-ifs, but not save.<br>"
                    + "<b>Editing anyway</b> risks one of you overwriting the other's changes.</body></html>",
                    "Tracker in use", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opts, opts[0]);
            if (a == 2 || a == JOptionPane.CLOSED_OPTION) return;
            ro = a == 0;
        }
        final boolean readOnly = ro;
        final String reason = why;
        final long started = System.nanoTime();
        busy.start("Opening " + f.getName() + "…");
        new SwingWorker<ProjectContext, Void>() {
            @Override protected ProjectContext doInBackground() throws Exception {
                return new ProjectContext(f, TemplateReader.read(f));
            }
            @Override protected void done() {
                busy.stop();
                ProjectContext ctx;
                try {
                    ctx = get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (java.util.concurrent.ExecutionException ex) {
                    error("Could not open " + f.getName(), ex.getCause() != null ? ex.getCause() : ex);
                    return;
                }
                try {
                    show(ctx, same, readOnly, reason);
                    LOG.info("Opened {} in {} ms{}", f, (System.nanoTime() - started) / 1_000_000, readOnly ? " read-only (" + reason + ")" : "");
                } catch (Exception | LinkageError | OutOfMemoryError ex) {
                    error("Could not open " + f.getName(), ex);
                }
            }
        }.execute();
    }

    /** Puts a freshly read tracker on screen and marks it as being edited. Runs on the UI thread. */
    private void show(ProjectContext ctx, boolean same, boolean readOnly, String why) {
        File f = ctx.file;
        Project p = ctx.project;
        ctx.readOnly = readOnly;
        ctx.readOnlyReason = why;
        if (!same || readOnly) releaseLock();
        boolean lockFailed = false;
        if (!readOnly) {
            ctx.lock = same && current != null && current.ctx.lock != null ? current.ctx.lock : EditLock.acquire(f);
            lockFailed = ctx.lock == null;
            lockTimer.restart();
        }
        current = new ProjectPanel(ctx);
        ctx.listen(s -> updateTitle());
        right.removeAll();
        right.add(current, BorderLayout.CENTER);
        banner.setOpaque(true);
        banner.setBackground(new Color(255, 236, 179));
        banner.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        banner.setText("<html><b>Read-only.</b> " + (why == null ? "" : why) + " You can look, present and try what-ifs; File &gt; Reload from disk to open it for editing later.</html>");
        if (readOnly) right.add(banner, BorderLayout.NORTH);
        right.revalidate();
        right.repaint();
        settings.lastFile = f.getAbsolutePath();
        try { settings.save(); } catch (IOException ex) { LOG.warn("Could not remember " + f + " as the last file opened", ex); }
        updateTitle();
        if (lockFailed)
            ErrorReporter.warn(this, "The app could not mark " + f.getName() + " as in use, because it cannot write the small\n"
                    + EditLock.lockFile(f).getName() + " file next to it (the folder may be read-only or still syncing).\n\n"
                    + "You can still edit and save, but other people opening this file will not be told you are editing it.",
                    "Could not mark the file as in use");
        if (p.templateVersion != null && !p.templateVersion.startsWith(Thresholds.CURRENT_TEMPLATE))
            JOptionPane.showMessageDialog(this, "This file was built on template " + p.templateVersion + ". The app works out the figures the way template "
                    + Thresholds.CURRENT_TEMPLATE + " does, so they may differ from what Excel shows in this file.", "Template version", JOptionPane.WARNING_MESSAGE);
    }

    void save() { save(null); }

    /**
     * Saves the open tracker on a background thread. The window is covered while it saves, so nothing can be
     * edited half way through. {@code then} runs on the UI thread only if the save succeeded.
     */
    private void save(Runnable then) {
        if (current == null || busy.isBusy()) return;
        ProjectContext ctx = current.ctx;
        if (ctx.readOnly) {
            JOptionPane.showMessageDialog(this, ctx.file.getName() + " is open read-only, so it cannot be saved from here.\n"
                    + "Your edits are a what-if. To make real changes, use File > Reload from disk once the other person is done.", "Read-only", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        EditLock.Holder other = EditLock.otherHolder(ctx.file);
        if (other != null) {
            int a = JOptionPane.showConfirmDialog(this, other.describe() + ".\nSave anyway? Whoever saves last wins.", "Tracker in use",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (a != JOptionPane.YES_OPTION) return;
        }
        if (ctx.file.lastModified() != ctx.loadedModified) {
            int a = JOptionPane.showConfirmDialog(this, ctx.file.getName() + " has changed on disk since you opened it (someone may have edited it in Excel).\n"
                    + "Save anyway and replace their changes?\n\nChoose No, then File > Reload from disk, to keep theirs.", "File changed on disk",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (a != JOptionPane.YES_OPTION) return;
        }
        final long started = System.nanoTime();
        busy.start("Saving " + ctx.file.getName() + "…");
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                TemplateWriter.save(ctx.project, ctx.file, settings.backupDir);
                return null;
            }
            @Override protected void done() {
                busy.stop();
                try {
                    get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (java.util.concurrent.ExecutionException ee) {
                    Throwable ex = ee.getCause() != null ? ee.getCause() : ee;
                    String hint = ex instanceof java.nio.file.FileSystemException || (ex.getMessage() != null && ex.getMessage().contains("used by another process"))
                            ? "\n\nIf the file is open in Excel, close it there and save again." : "";
                    error("Could not save " + ctx.file.getName() + hint, ex);
                    return;
                }
                ctx.saved();
                LOG.info("Saved {} in {} ms", ctx.file, (System.nanoTime() - started) / 1_000_000);
                if (ctx.lock != null) ctx.lock.touch(); else ctx.lock = EditLock.acquire(ctx.file);
                status.setText("Saved " + ctx.file.getName() + " at " + new java.text.SimpleDateFormat("h:mm a").format(new java.util.Date())
                        + ". Excel recalculates the workbook when it next opens it.");
                if (then != null) then.run();
            }
        }.execute();
    }

    /**
     * Runs {@code then} once it is safe to drop the open tracker: straight away when nothing is unsaved, otherwise
     * after asking, and after a successful save if the person chose to save. Cancel (or a failed save) does nothing.
     */
    private void whenSafeToDiscard(Runnable then) {
        if (busy.isBusy()) return;
        if (current == null || !current.ctx.dirty) { then.run(); return; }
        int a = JOptionPane.showConfirmDialog(this, "Save the changes to " + current.ctx.file.getName() + " first?", "Unsaved changes",
                JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.CANCEL_OPTION || a == JOptionPane.CLOSED_OPTION) return;
        if (a == JOptionPane.YES_OPTION) save(then);
        else then.run();
    }

    private void exitApp() {
        rememberWindow();
        releaseLock();
        LOG.info("Closed");
        dispose();
        System.exit(0);
    }

    private void updateTitle() {
        if (current == null) { setTitle("Contract Performance Tracker"); return; }
        ProjectContext c = current.ctx;
        setTitle((c.dirty ? "• " : "") + (c.readOnly ? "[Read-only] " : "") + c.file.getName() + " — Contract Performance Tracker");
        status.setText(c.dirty ? "Unsaved changes (Ctrl+S to save into " + c.file.getName() + ")" : c.file.getAbsolutePath());
    }

    private void touchLock() {
        if (current == null || current.ctx.readOnly || current.ctx.lock == null) return;
        EditLock.Holder other = EditLock.otherHolder(current.ctx.file);
        if (other != null) status.setText("Note: " + other.describe() + ". Coordinate before saving.");
        else if (current.ctx.lock.touch()) lockRefreshWarned = false;
        else if (!lockRefreshWarned) {
            lockRefreshWarned = true;
            status.setText("Note: could not refresh the in-use marker for " + current.ctx.file.getName() + ". Others may not see you are editing it.");
        }
    }
    private boolean lockRefreshWarned;

    private void releaseLock() {
        lockTimer.stop();
        if (current != null && current.ctx.lock != null) { current.ctx.lock.release(); current.ctx.lock = null; }
    }

    private org.evmtracker.present.Summary summary() {
        org.evmtracker.present.Summary s = new org.evmtracker.present.Summary(current.ctx.file, current.ctx.engine, java.time.LocalDate.now());
        s.unsaved = current.ctx.dirty;
        return s;
    }

    private void exportCurrent() {
        if (current == null) return;
        org.evmtracker.present.Summary s = summary();
        File f = choosePptx(this, current.ctx.file.getParentFile(), "PMO " + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"))
                + " - " + s.contract.replaceAll("[\\\\/:*?\"<>|]", "-") + ".pptx");
        if (f == null) return;
        try {
            org.evmtracker.present.PptxExport.write(org.evmtracker.present.Deck.forContract(s), f);
            status.setText("Saved slides to " + f);
            offerToOpen(this, f);
        } catch (Exception | LinkageError ex) {
            error("Could not save " + f.getName() + "\n\nIf it is open in PowerPoint, close it there and try again.", ex);
        }
    }

    void portfolio(File folder) {
        new PortfolioWindow(this, folder, this::open).setVisible(true);
    }

    /** Asks where to save a .pptx, confirming before replacing a file. */
    static File choosePptx(Component parent, File dir, String name) {
        JFileChooser fc = new JFileChooser(dir);
        fc.setSelectedFile(new File(dir, name));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PowerPoint (*.pptx)", "pptx"));
        if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".pptx")) f = new File(f.getParentFile(), f.getName() + ".pptx");
        if (f.exists() && JOptionPane.showConfirmDialog(parent, f.getName() + " already exists. Replace it?", "Replace", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
            return null;
        return f;
    }

    static void offerToOpen(Component parent, File f) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) return;
        if (JOptionPane.showConfirmDialog(parent, "Saved " + f.getName() + ". Open it now?", "Exported", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            try { Desktop.getDesktop().open(f); }
            catch (Exception ex) { ErrorReporter.error(parent, "Saved " + f.getName() + ", but could not open it. Open it from its folder instead.", ex); }
        }
    }

    private void error(String what, Throwable ex) {
        ErrorReporter.error(this, what, ex);
    }

    public static void main(String[] args) {
        LOG.info("Starting Contract Performance Tracker {} on Java {} ({} {}), user {}", VERSION, System.getProperty("java.version"),
                System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("user.name"));
        ErrorReporter.install(null);
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ex) { LOG.warn("Could not use the system look and feel; using the default", ex); }
        SwingUtilities.invokeLater(() -> {
            TrackerApp app = new TrackerApp();
            ErrorReporter.install(app);
            app.setVisible(true);
            if (app.settings.loadProblem != null)
                ErrorReporter.warn(app, app.settings.loadProblem, "Settings not loaded");
            if (args.length == 2 && "--warm-up".equals(args[0])) app.warmUp(new File(args[1]));
            else if (args.length > 0) app.open(new File(args[0]));
        });
    }

    /**
     * Build-time training run (see the windows-app profile in pom.xml): opens a sample tracker, shows every tab,
     * saves a copy and exports slides, then exits. Run with -XX:ArchiveClassesAtExit or AutoCreateSharedArchive,
     * it records the classes the app uses in a class-data archive shipped with the app, so later starts are faster.
     */
    private void warmUp(File sample) {
        LOG.info("Warm-up run with {}", sample);
        open(sample);
        Timer wait = new Timer(100, null);
        wait.addActionListener(e -> {
            if (busy.isBusy()) return;
            wait.stop();
            try {
                if (current == null) throw new IllegalStateException("could not open " + sample);
                JTabbedPane tabs = (JTabbedPane) current.getComponent(0);
                for (int i = 0; i < tabs.getTabCount(); i++) {
                    tabs.setSelectedIndex(i);
                    tabs.paintImmediately(tabs.getBounds());
                }
                File tmp = File.createTempFile("evm-warmup", ".xlsx");
                java.nio.file.Files.copy(sample.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                TemplateWriter.save(current.ctx.project, tmp, null);
                File pptx = File.createTempFile("evm-warmup", ".pptx");
                org.evmtracker.present.PptxExport.write(org.evmtracker.present.Deck.forContract(summary()), pptx);
                tmp.delete();
                pptx.delete();
                LOG.info("Warm-up run done");
                releaseLock();
                System.exit(0);
            } catch (Exception | LinkageError ex) {
                LOG.error("Warm-up run failed", ex);
                System.exit(1);
            }
        });
        wait.start();
    }
}
