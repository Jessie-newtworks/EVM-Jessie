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
        engine = Engine.run(project);
        for (Listener l : listeners) l.recalculated(structural);
    }
    public void saved() { dirty = false; loadedModified = file.lastModified(); for (Listener l : listeners) l.recalculated(false); }
}
