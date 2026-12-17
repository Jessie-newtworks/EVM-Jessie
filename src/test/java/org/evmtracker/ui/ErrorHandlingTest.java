package org.evmtracker.ui;

import org.evmtracker.present.Deck;
import org.evmtracker.present.PptxExport;
import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;

import static org.junit.Assert.*;

public class ErrorHandlingTest {
    @Test public void describeNamesErrorsWithoutAMessage() {
        assertEquals("NullPointerException", ErrorReporter.describe(new NullPointerException()));
        assertEquals("IOException: Access is denied", ErrorReporter.describe(new IOException("Access is denied")));
    }

    @Test public void failedExportLeavesNoTemporaryFile() throws Exception {
        File dir = Files.createTempDirectory("export").toFile();
        File target = new File(dir, "Deck.pptx");
        assertTrue(target.mkdir());                       // a folder where the file should go: the final replace fails
        assertTrue(new File(target, "keep.txt").createNewFile());
        try {
            PptxExport.write(Collections.<Deck.Slide>emptyList(), target);
            fail("expected the export to fail");
        } catch (IOException expected) { }
        assertFalse(new File(dir, ".Deck.pptx.saving").exists());
    }

    @Test public void unreadableSettingsAreReportedNotIgnored() throws Exception {
        String home = System.getProperty("user.home");
        File fake = Files.createTempDirectory("home").toFile();
        File settings = new File(new File(fake, ".evm-tracker"), "settings.properties");
        assertTrue(settings.getParentFile().mkdirs());
        FileWriter w = new FileWriter(settings);
        w.write("folder.0=C:\\\\x\\uZZZZ\n");              // a broken \\u escape: Properties cannot read it
        w.close();
        try {
            System.setProperty("user.home", fake.getPath());
            AppSettings s = AppSettings.load();
            assertNotNull(s.loadProblem);
            assertTrue(s.folders.isEmpty());
        } finally {
            System.setProperty("user.home", home);
        }
    }
}
