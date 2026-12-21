package org.evmtracker.ui;

import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** The folders the app looks in (for example synced SharePoint libraries) and the tracker files in them. */
public class LibraryPanel extends JPanel {
    private static final int MAX_DEPTH = 4;
    private final AppSettings settings;
    private final Consumer<File> open, portfolio;
    private final JTree tree = new JTree();
    private final JTextField filter = new JTextField();
    private final Timer filterDelay = new Timer(120, e -> showTree());
    /** The folders as last read from disk: one entry per listed folder, null where the folder is missing. */
    private List<Entry> scanned = new ArrayList<>();
    private int scanGeneration;

    /** A folder or tracker file as read from disk. */
    static final class Entry {
        final File file;
        final boolean dir;
        final List<Entry> kids = new ArrayList<>();
        Entry(File f, boolean d) { file = f; dir = d; }
    }

    static class FileNode {
        final File file; final String label;
        FileNode(File f, String l) { file = f; label = l; }
        @Override public String toString() { return label; }
    }

    public LibraryPanel(AppSettings settings, Consumer<File> open, Consumer<File> portfolio) {
        super(new BorderLayout(4, 4));
        this.settings = settings;
        this.open = open;
        this.portfolio = portfolio;
        JPanel top = new JPanel(new GridLayout(0, 1, 2, 2));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton add = new JButton("Add folder…");
        add.setToolTipText("Pick a folder holding tracker .xlsx files, such as a SharePoint library synced with OneDrive");
        add.addActionListener(e -> addFolder());
        JButton remove = new JButton("Remove");
        remove.setToolTipText("Stop listing the selected folder (no files are deleted)");
        remove.addActionListener(e -> removeFolder());
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> reload());
        JButton port = new JButton("Portfolio");
        port.setToolTipText("Every tracker in the selected folder side by side, to present or export for the PMO review");
        port.addActionListener(e -> {
            File d = selectedFolder();
            if (d == null && settings.folders.size() == 1) d = settings.folders.get(0);
            if (d == null) JOptionPane.showMessageDialog(this, "Select a folder in the list first.");
            else portfolio.accept(d);
        });
        buttons.add(add); buttons.add(remove); buttons.add(refresh);
        top.add(buttons);
        port.setText("Portfolio of the selected folder (PMO review)…");
        top.add(port);
        filter.setToolTipText("Type to filter file names");
        // Filtering works on the folder listing already read, so typing never touches the disk (slow on synced folders).
        filterDelay.setRepeats(false);
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filterDelay.restart(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filterDelay.restart(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filterDelay.restart(); }
        });
        JPanel f = new JPanel(new BorderLayout(4, 0));
        f.add(new JLabel(" Filter:"), BorderLayout.WEST);
        f.add(filter, BorderLayout.CENTER);
        top.add(f);
        add(top, BorderLayout.NORTH);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2) return;
                TreePath tp = tree.getPathForLocation(e.getX(), e.getY());
                if (tp == null) return;
                Object o = ((DefaultMutableTreeNode) tp.getLastPathComponent()).getUserObject();
                if (o instanceof FileNode && ((FileNode) o).file.isFile()) open.accept(((FileNode) o).file);
            }
        });
        add(new JScrollPane(tree), BorderLayout.CENTER);
        JLabel hint = new JLabel("<html><small>Double-click a file to open it. Files stay where they are; the app reads and saves them in place.</small></html>");
        hint.setForeground(Color.DARK_GRAY);
        add(hint, BorderLayout.SOUTH);
        reload();
    }

    /** The folder selected in the tree (a file's folder when a file is selected), or null. */
    public File selectedFolder() {
        TreePath tp = tree.getSelectionPath();
        if (tp == null) return null;
        Object o = ((DefaultMutableTreeNode) tp.getLastPathComponent()).getUserObject();
        if (!(o instanceof FileNode)) return null;
        File f = ((FileNode) o).file;
        return f.isDirectory() ? f : f.getParentFile();
    }

    void addFolder() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Folder with tracker files (for example a synced SharePoint library)");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File d = fc.getSelectedFile();
        if (!settings.folders.contains(d)) settings.folders.add(d);
        persist();
        reload();
    }

    void removeFolder() {
        TreePath tp = tree.getSelectionPath();
        if (tp == null || tp.getPathCount() < 2) { JOptionPane.showMessageDialog(this, "Select a folder at the top level of the list first."); return; }
        Object o = ((DefaultMutableTreeNode) tp.getPathComponent(1)).getUserObject();
        if (!(o instanceof FileNode)) return;
        File d = ((FileNode) o).file;
        if (JOptionPane.showConfirmDialog(this, "Stop listing " + d + "?\nNo files are deleted.", "Remove folder", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        settings.folders.remove(d);
        persist();
        reload();
    }

    private void persist() {
        try { settings.save(); } catch (IOException e) { ErrorReporter.error(this, "Could not save the folder list.", e); }
    }

    /** Reads the folders again from disk on a background thread, then shows them. */
    public void reload() {
        final List<File> folders = new ArrayList<>(settings.folders);
        final int gen = ++scanGeneration;
        if (scanned.isEmpty() && !folders.isEmpty()) {
            DefaultMutableTreeNode root = new DefaultMutableTreeNode("Folders");
            root.add(new DefaultMutableTreeNode("Reading the folders…"));
            tree.setModel(new DefaultTreeModel(root));
        }
        new SwingWorker<List<Entry>, Void>() {
            @Override protected List<Entry> doInBackground() {
                List<Entry> out = new ArrayList<>();
                for (File d : folders) {
                    if (!d.isDirectory()) { out.add(new Entry(d, false)); continue; }
                    Entry e = new Entry(d, true);
                    scan(e, 0);
                    out.add(e);
                }
                return out;
            }
            @Override protected void done() {
                if (gen != scanGeneration) return; // a newer scan was started
                try {
                    scanned = get();
                } catch (Exception ex) {
                    ErrorReporter.error(LibraryPanel.this, "Could not list the tracker folders.", ex.getCause() != null ? ex.getCause() : ex);
                    return;
                }
                showTree();
            }
        }.execute();
    }

    /** Builds the tree from the last listing, keeping only files whose names match the filter. */
    private void showTree() {
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("Folders");
        String q = filter.getText().trim().toLowerCase();
        for (Entry d : scanned) {
            File f = d.file;
            DefaultMutableTreeNode n = new DefaultMutableTreeNode(new FileNode(f, f.getName().isEmpty() ? f.getPath() : f.getName() + "   (" + f.getParent() + ")"));
            if (!d.dir) n.add(new DefaultMutableTreeNode("— not found or not synced —"));
            else addMatching(d, n, q);
            root.add(n);
        }
        if (settings.folders.isEmpty()) root.add(new DefaultMutableTreeNode("Add a folder to list its tracker files"));
        tree.setModel(new DefaultTreeModel(root));
        for (int i = 0; i < tree.getRowCount() && i < 400; i++) tree.expandRow(i);
    }

    private static boolean addMatching(Entry dir, DefaultMutableTreeNode node, String q) {
        boolean any = false;
        for (Entry e : dir.kids) {
            String n = e.file.getName();
            if (e.dir) {
                DefaultMutableTreeNode sub = new DefaultMutableTreeNode(new FileNode(e.file, n));
                if (addMatching(e, sub, q)) { node.add(sub); any = true; }
            } else if (q.isEmpty() || n.toLowerCase().contains(q)) {
                node.add(new DefaultMutableTreeNode(new FileNode(e.file, n)));
                any = true;
            }
        }
        return any;
    }

    /** Lists .xlsx files and the sub-folders that hold some, skipping Office lock files (~$) and hidden files. */
    private static boolean scan(Entry dir, int depth) {
        File[] fs = dir.file.listFiles();
        if (fs == null) return false;
        Arrays.sort(fs, Comparator.comparing((File f) -> !f.isDirectory()).thenComparing(f -> f.getName().toLowerCase()));
        boolean any = false;
        for (File f : fs) {
            String n = f.getName();
            if (n.startsWith("~$") || n.startsWith(".")) continue;
            if (f.isDirectory()) {
                if (depth >= MAX_DEPTH) continue;
                Entry sub = new Entry(f, true);
                if (scan(sub, depth + 1)) { dir.kids.add(sub); any = true; }
            } else if (n.toLowerCase().endsWith(".xlsx")) {
                dir.kids.add(new Entry(f, false));
                any = true;
            }
        }
        return any;
    }
}
