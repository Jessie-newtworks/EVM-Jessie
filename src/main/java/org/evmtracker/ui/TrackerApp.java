package org.evmtracker.ui;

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
    public static final String VERSION = "0.1.0";
    private final AppSettings settings = AppSettings.load();
    private final JPanel right = new JPanel(new BorderLayout());
    private final JLabel status = new JLabel(" ");
    private ProjectPanel current;
    private final JMenuItem saveItem = new JMenuItem("Save");

    public TrackerApp() {
        super("Contract Performance Tracker");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { if (confirmDiscard()) { dispose(); System.exit(0); } }
        });
        LibraryPanel lib = new LibraryPanel(settings, this::open);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lib, right);
        split.setDividerLocation(300);
        right.add(welcome(), BorderLayout.CENTER);
        getContentPane().add(split, BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        getContentPane().add(status, BorderLayout.SOUTH);
        setJMenuBar(menus());
        setSize(1500, 950);
        setLocationByPlatform(true);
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
        open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask()));
        open.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(settings.folders.isEmpty() ? null : settings.folders.get(0));
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Tracker workbooks (*.xlsx)", "xlsx"));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) open(fc.getSelectedFile());
        });
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask()));
        saveItem.addActionListener(e -> save());
        JMenuItem reload = new JMenuItem("Reload from disk");
        reload.addActionListener(e -> { if (current != null && confirmDiscard()) { current.ctx.dirty = false; open(current.ctx.file); } });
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
        exit.addActionListener(e -> { if (confirmDiscard()) System.exit(0); });
        file.add(open); file.add(saveItem); file.add(reload); file.addSeparator(); file.add(backups); file.addSeparator(); file.add(exit);
        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Contract Performance Tracker (desktop) " + VERSION + "\nWorks with tracker template v7.2.\nJava " + System.getProperty("java.version")));
        help.add(about);
        mb.add(file); mb.add(help);
        return mb;
    }

    void open(File f) {
        if (!confirmDiscard()) return;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Project p = TemplateReader.read(f);
            ProjectContext ctx = new ProjectContext(f, p);
            current = new ProjectPanel(ctx);
            ctx.listen(s -> updateTitle());
            right.removeAll();
            right.add(current, BorderLayout.CENTER);
            right.revalidate();
            right.repaint();
            settings.lastFile = f.getAbsolutePath();
            try { settings.save(); } catch (IOException ignored) { }
            updateTitle();
            if (p.templateVersion != null && !p.templateVersion.startsWith(Thresholds.CURRENT_TEMPLATE))
                JOptionPane.showMessageDialog(this, "This file was built on template " + p.templateVersion + ". The app works out the figures the way template "
                        + Thresholds.CURRENT_TEMPLATE + " does, so they may differ from what Excel shows in this file.", "Template version", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            error("Could not open " + f.getName(), ex);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    void save() {
        if (current == null) return;
        ProjectContext ctx = current.ctx;
        if (ctx.file.lastModified() != ctx.loadedModified) {
            int a = JOptionPane.showConfirmDialog(this, ctx.file.getName() + " has changed on disk since you opened it (someone may have edited it in Excel).\n"
                    + "Save anyway and replace their changes?\n\nChoose No, then File > Reload from disk, to keep theirs.", "File changed on disk",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (a != JOptionPane.YES_OPTION) return;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            TemplateWriter.save(ctx.project, ctx.file, settings.backupDir);
            ctx.saved();
            status.setText("Saved " + ctx.file.getName() + " at " + new java.text.SimpleDateFormat("h:mm a").format(new java.util.Date())
                    + ". Excel recalculates the workbook when it next opens it.");
        } catch (Exception ex) {
            String hint = ex instanceof java.nio.file.FileSystemException || (ex.getMessage() != null && ex.getMessage().contains("used by another process"))
                    ? "\n\nIf the file is open in Excel, close it there and save again." : "";
            error("Could not save " + ctx.file.getName() + hint, ex);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private boolean confirmDiscard() {
        if (current == null || !current.ctx.dirty) return true;
        int a = JOptionPane.showConfirmDialog(this, "Save the changes to " + current.ctx.file.getName() + " first?", "Unsaved changes",
                JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.CANCEL_OPTION || a == JOptionPane.CLOSED_OPTION) return false;
        if (a == JOptionPane.YES_OPTION) { save(); return !current.ctx.dirty; }
        return true;
    }

    private void updateTitle() {
        if (current == null) { setTitle("Contract Performance Tracker"); return; }
        ProjectContext c = current.ctx;
        setTitle((c.dirty ? "• " : "") + c.file.getName() + " — Contract Performance Tracker");
        status.setText(c.dirty ? "Unsaved changes (Ctrl+S to save into " + c.file.getName() + ")" : c.file.getAbsolutePath());
    }

    private void error(String what, Exception ex) {
        JOptionPane.showMessageDialog(this, what + "\n\n" + ex.getClass().getSimpleName() + ": " + ex.getMessage(), "Problem", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        System.setProperty("org.apache.poi.util.POILogger", "org.apache.poi.util.NullLogger");
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> {
            TrackerApp app = new TrackerApp();
            app.setVisible(true);
            if (args.length > 0) app.open(new File(args[0]));
        });
    }
}
