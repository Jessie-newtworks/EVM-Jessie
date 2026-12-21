package org.evmtracker.present;

import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class DeckTest {
    static List<Summary> golden() {
        File[] fs = new File("src/test/resources/golden").listFiles((d, n) -> n.endsWith(".xlsx"));
        Arrays.sort(fs);
        List<Summary> out = new ArrayList<Summary>();
        for (File f : fs) out.add(Summary.read(f, LocalDate.of(2026, 12, 17)));
        return out;
    }

    @Test public void portfolioDeckDrawsAndExports() throws Exception {
        List<Summary> all = golden();
        for (Summary s : all) assertNull(s.file.getName() + ": " + s.error, s.error);
        List<Deck.Slide> deck = Deck.forPortfolio("golden", all);
        assertEquals(1 + 2 * all.size(), deck.size());
        BufferedImage img = new BufferedImage(Canvas.W, Canvas.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        for (int i = 0; i < deck.size(); i++) deck.get(i).draw(new G2Canvas(g), i + 1, deck.size());
        g.dispose();
        File out = File.createTempFile("deck", ".pptx");
        PptxExport.write(deck, out);
        XMLSlideShow back = new XMLSlideShow(new FileInputStream(out));
        assertEquals(deck.size(), back.getSlides().size());
        // the trend charts are native PowerPoint charts (two per contract), not pictures
        assertEquals(2 * all.size(), back.getCharts().size());
        assertTrue(back.getPictureData().isEmpty());
        back.close();
        out.delete();
    }

    @Test public void unreadableFileIsListedNotFatal() throws Exception {
        File bad = File.createTempFile("not-a-tracker", ".xlsx");
        Summary s = Summary.read(bad, LocalDate.now());
        assertNotNull(s.error);
        List<Deck.Slide> deck = Deck.forPortfolio("x", Arrays.asList(s));
        assertEquals(1, deck.size());
        bad.delete();
    }
}
