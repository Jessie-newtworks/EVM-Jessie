package org.evmtracker.ui;

import org.evmtracker.present.Deck;
import org.evmtracker.present.PptxExport;
import org.evmtracker.present.PresentWindow;
import org.evmtracker.present.Summary;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Every tracker in a folder side by side, for the monthly PMO review: status, key figures, who is editing. */
public class PortfolioWindow extends JFrame {
    private final File folder;
    private final Consumer<File> open;
    private final List<Summary> rows = new ArrayList<Summary>();
    private final List<String> editing = new ArrayList<String>();
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final JLabel status = new JLabel(" ");
    private final JButton present = new JButton("Present"), export = new JButton("Export to PowerPoint…"), refresh = new JButton("Refresh");

    public PortfolioWindow(Component owner, File folder, Consumer<File> open) {
        super("Portfolio — " + folder.getName());
        this.folder = folder;
        this.open = open;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton openBtn = new JButton("Open selected");
        bar.add(refresh); bar.add(openBtn); bar.add(present); bar.add(export);
        JLabel hint = new JLabel("  Double-click a contract to open it. Present and Export use every readable tracker in the folder, in the order shown.");
        hint.setForeground(Color.DARK_GRAY);
        bar.add(hint);
        refresh.addActionListener(e -> load());
        openBtn.addActionListener(e -> openSelected());
        present.addActionListener(e -> PresentWindow.show(this, deck()));
        present.setToolTipText("Full screen (F5). Arrow keys or click to move; Esc to stop.");
        export.addActionListener(e -> exportDeck());
        getRootPane().registerKeyboardAction(e -> PresentWindow.show(this, deck()), KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        table.setRowHeight(24);
        Tables.styleHeader(table);
        table.setAutoCreateRowSorter(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        Renderer rend = new Renderer();
        table.setDefaultRenderer(Object.class, rend);
        table.setDefaultRenderer(Double.class, rend);
        table.setDefaultRenderer(Integer.class, rend);
        int[] widths = {80, 170, 200, 110, 110, 80, 105, 110, 110, 50, 50, 95, 170, 240};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) openSelected(); }
        });
        getContentPane().add(bar, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        getContentPane().add(status, BorderLayout.SOUTH);
        Screens.fit(this, 1450, 720, 0.9, owner);
        load();
    }

    private void load() {
        final List<File> files = new ArrayList<File>();
        scan(folder, files, 0);
        rows.clear();
        editing.clear();
        model.fireTableDataChanged();
        refresh.setEnabled(false); present.setEnabled(false); export.setEnabled(false);
        status.setText("Reading " + files.size() + " tracker file" + (files.size() == 1 ? "" : "s") + "…");
        final List<Integer> order = new ArrayList<Integer>();
        new SwingWorker<Void, Object[]>() {
            @Override protected Void doInBackground() throws Exception {
                // Several files at once: most of the time goes on waiting for the disk or OneDrive, and each read
                // now needs little memory. Results show as they arrive and are kept in folder order.
                int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
                java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(threads, r -> {
                    Thread t = new Thread(r, "portfolio-reader");
                    t.setDaemon(true);
                    return t;
                });
                try {
                    java.util.concurrent.CompletionService<Object[]> cs = new java.util.concurrent.ExecutorCompletionService<Object[]>(pool);
                    for (int i = 0; i < files.size(); i++) {
                        final int idx = i;
                        final File f = files.get(i);
                        cs.submit(() -> {
                            Summary s = Summary.read(f, LocalDate.now());
                            EditLock.Holder h = EditLock.otherHolder(f);
                            String who = h != null ? h.user + " on " + h.computer : EditLock.openInExcelHere(f) ? "Excel on this computer" : "";
                            return new Object[]{idx, s, who};
                        });
                    }
                    for (int i = 0; i < files.size(); i++) publish(cs.take().get());
                } finally {
                    pool.shutdownNow();
                }
                return null;
            }
            @Override protected void process(List<Object[]> chunk) {
                for (Object[] r : chunk) {
                    int idx = (Integer) r[0];
                    int at = 0;
                    while (at < order.size() && order.get(at) < idx) at++;
                    order.add(at, idx);
                    rows.add(at, (Summary) r[1]);
                    editing.add(at, (String) r[2]);
                }
                model.fireTableDataChanged();
                status.setText("Read " + rows.size() + " of " + files.size() + "…");
            }
            @Override protected void done() {
                try { get(); }
                catch (Exception ex) { ErrorReporter.error(PortfolioWindow.this, "Stopped reading the folder " + folder.getName() + " part way.", ex.getCause() != null ? ex.getCause() : ex); }
                int bad = 0;
                for (Summary s : rows) if (s.engine == null) bad++;
                status.setText(rows.size() + " tracker file" + (rows.size() == 1 ? "" : "s") + " in " + folder
                        + (bad > 0 ? "  ·  " + bad + " could not be read (not a v7.2 tracker, or open and locked)" : "")
                        + "  ·  figures are as saved in each file");
                refresh.setEnabled(true); present.setEnabled(true); export.setEnabled(true);
            }
        }.execute();
    }

    private static void scan(File dir, List<File> out, int depth) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        Arrays.sort(fs, Comparator.comparing((File f) -> f.isDirectory()).thenComparing(f -> f.getName().toLowerCase()));
        for (File f : fs) {
            String n = f.getName();
            if (n.startsWith("~$") || n.startsWith(".")) continue;
            if (f.isDirectory()) { if (depth < 4) scan(f, out, depth + 1); }
            else if (n.toLowerCase().endsWith(".xlsx")) out.add(f);
        }
    }

    /** The slides in the order the table shows (so sorting by status puts the reds first). */
    private List<Deck.Slide> deck() {
        List<Summary> ordered = new ArrayList<Summary>();
        for (int i = 0; i < table.getRowCount(); i++) ordered.add(rows.get(table.convertRowIndexToModel(i)));
        return Deck.forPortfolio(folder.getName(), ordered);
    }

    private void exportDeck() {
        String name = "PMO review " + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) + " - " + folder.getName() + ".pptx";
        File f = TrackerApp.choosePptx(this, folder, name);
        if (f == null) return;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            List<Deck.Slide> d = deck();
            PptxExport.write(d, f);
            status.setText("Saved " + d.size() + " slides to " + f);
            TrackerApp.offerToOpen(this, f);
        } catch (Exception | LinkageError ex) {
            ErrorReporter.error(this, "Could not save " + f.getName() + "\n\nIf it is open in PowerPoint, close it there and try again.", ex);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void openSelected() {
        int r = table.getSelectedRow();
        if (r < 0) return;
        open.accept(rows.get(table.convertRowIndexToModel(r)).file);
    }

    private static final String[] COLS = {"Status", "Contract", "Description", "Type", "PM", "Data date", "BAC", "EAC w/ reserve", "VAC w/ reserve",
            "CPI", "SPI", "Forecast finish", "Being edited by", "File"};

    private class Model extends AbstractTableModel {
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        @Override public Class<?> getColumnClass(int c) { return c >= 5 && c <= 11 ? Double.class : c == 0 ? Integer.class : String.class; }
        @Override public Object getValueAt(int r, int c) {
            Summary s = rows.get(r);
            if (s.engine == null) {
                if (c == 0) return 9;
                if (c == 1) return s.file.getName();
                if (c == 2) return "Could not read: " + s.error;
                if (c == 13) return rel(s.file);
                return c >= 5 && c <= 11 ? null : "";
            }
            switch (c) {
                case 0: return s.overall == Thresholds.Level.RED ? 0 : s.overall == Thresholds.Level.AMBER ? 1 : 2;
                case 1: return s.contract;
                case 2: return s.description;
                case 3: return s.type;
                case 4: return s.pm;
                case 5: return s.dataDate == 0 ? null : s.dataDate;
                case 6: return s.bac;
                case 7: return s.eac;
                case 8: return s.vac;
                case 9: return s.hasCpi ? s.cpi : null;
                case 10: return s.hasSpi ? s.spi : null;
                case 11: return s.finish == 0 ? null : s.finish;
                case 12: return editing.get(r);
                default: return rel(s.file);
            }
        }
    }

    private String rel(File f) {
        String a = folder.getAbsolutePath(), b = f.getAbsolutePath();
        return b.startsWith(a) ? b.substring(a.length() + 1) : b;
    }

    private class Renderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            int c = t.convertColumnIndexToModel(col);
            Summary s = rows.get(t.convertRowIndexToModel(row));
            String shown;
            if (v == null) shown = "";
            else if (c == 0) shown = s.engine == null ? "ERROR" : (s.overall == Thresholds.Level.RED ? "RED · " + s.reds : s.overall == Thresholds.Level.AMBER ? "AMBER · " + s.ambers : "GREEN");
            else if (c == 5 || c == 11) shown = Fmt.date((Double) v);
            else if (c >= 6 && c <= 8) shown = Fmt.money((Double) v);
            else if (c == 9 || c == 10) shown = Fmt.idx((Double) v);
            else shown = v.toString();
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, shown, sel, foc, row, col);
            l.setHorizontalAlignment(c >= 6 && c <= 8 ? RIGHT : c == 0 || c == 5 || (c >= 9 && c <= 11) ? CENTER : LEFT);
            l.setFont(l.getFont().deriveFont(c == 0 || c == 1 ? Font.BOLD : Font.PLAIN));
            if (!sel) {
                l.setBackground(Tables.stripe(Color.WHITE, row));
                l.setForeground(Color.BLACK);
                if (c == 0) { l.setBackground(s.engine == null ? Color.GRAY : Deck.color(s.overall)); l.setForeground(Color.WHITE); }
                if (c == 8 && v != null) l.setForeground((Double) v < 0 ? new Color(198, 40, 40) : new Color(46, 125, 50));
                if ((c == 9 || c == 10) && v != null) l.setForeground(Deck.color(levelOf(s, c == 9 ? "CPI" : "SPI")).darker());
                if (c == 12 && !shown.isEmpty()) l.setForeground(new Color(180, 90, 0));
                if (c == 2 && s.engine == null) l.setForeground(new Color(198, 40, 40));
            }
            return l;
        }
    }

    private static Thresholds.Level levelOf(Summary s, String m) {
        for (Thresholds.Result r : s.thresholds) if (r.measure.equals(m)) return r.level;
        return Thresholds.Level.NA;
    }
}
