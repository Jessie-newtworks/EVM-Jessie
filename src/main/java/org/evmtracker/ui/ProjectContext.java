package org.evmtracker.ui;

import org.evmtracker.calc.Engine;
import org.evmtracker.model.Project;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The open project: its file, its data, the latest calculation and whether it has unsaved changes. */
public class ProjectContext {
    public interface Listener { void recalculated(boolean structural); }

    public final File file;
    public final Project project;
    public Engine engine;
    public boolean dirty;
    public long loadedModified;
    /** Opened while someone else was editing: edits are a what-if and cannot be saved. */
    public boolean readOnly;
    public String readOnlyReason;
    public EditLock lock;
    private final List<Listener> listeners = new ArrayList<Listener>();

    public ProjectContext(File file, Project p) {
        this.file = file;
        this.project = p;
        this.loadedModified = file.lastModified();
        this.engine = Engine.run(p);
    }

    public void listen(Listener l) { listeners.add(l); }

    /** Call after any edit: recalculates and tells every screen. */
    public void changed() { changed(false); }
    /** @param structural true when lines, CLINs or cost types changed (lists and row labels must rebuild) */
    public void changed(boolean structural) {
        dirty = true;
        Engine next;
        try {
            next = Engine.run(project);
        } catch (RuntimeException e) {
            // Keep the last good figures so the screens stay consistent; the typed value is kept and can be fixed.
            ErrorReporter.warn(null, "The figures could not be worked out after that change:\n" + ErrorReporter.describe(e)
                    + "\n\nThe value you typed is kept, but the figures on screen are from before it."
                    + "\nCorrect or clear the value and the figures will update.", "Figures not updated", e);
            return;
        }
        engine = next;
        for (Listener l : listeners) l.recalculated(structural);
    }
    public void saved() { dirty = false; loadedModified = file.lastModified(); for (Listener l : listeners) l.recalculated(false); }
}
