package org.evmtracker.ui;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class EditLockTest {
    private static void writeLock(File xlsx, String user, String pc, long heartbeat) throws Exception {
        FileWriter w = new FileWriter(EditLock.lockFile(xlsx));
        w.write("user=" + user + "\ncomputer=" + pc + "\nsince=" + heartbeat + "\nheartbeat=" + heartbeat + "\n");
        w.close();
    }

    @Test public void seesOthersIgnoresSelfAndStale() throws Exception {
        File dir = Files.createTempDirectory("lock").toFile();
        File x = new File(dir, "T.xlsx");
        x.createNewFile();
        assertNull(EditLock.otherHolder(x));

        EditLock mine = EditLock.acquire(x);
        assertNotNull(mine);
        assertTrue(EditLock.lockFile(x).isFile());
        assertNull("my own lock is not someone else's", EditLock.otherHolder(x));
        mine.release();
        assertFalse(EditLock.lockFile(x).exists());

        writeLock(x, "jdoe", "PMO-LAPTOP7", System.currentTimeMillis());
        EditLock.Holder h = EditLock.otherHolder(x);
        assertNotNull(h);
        assertEquals("jdoe", h.user);
        assertTrue(h.describe().startsWith("jdoe on PMO-LAPTOP7"));

        EditLock mine2 = EditLock.acquire(x);   // "open for editing anyway" takes it over
        writeLock(x, "jdoe", "PMO-LAPTOP7", System.currentTimeMillis()); // ...and they take it back
        mine2.release();
        assertTrue("release leaves someone else's lock alone", EditLock.lockFile(x).exists());

        writeLock(x, "jdoe", "PMO-LAPTOP7", System.currentTimeMillis() - EditLock.STALE_MS - 1000);
        assertNull("a lock left by a crash is ignored", EditLock.otherHolder(x));

        new File(dir, "~$T.xlsx").createNewFile();
        assertTrue(EditLock.openInExcelHere(x));
    }
}
