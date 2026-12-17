package org.evmtracker.present;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

/** Developer aid: writes the PMO deck for the golden files as PNGs and a .pptx into the given folder. */
public class DeckPreview {
    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        dir.mkdirs();
        List<Deck.Slide> deck = Deck.forPortfolio("PMO/03_Tracker", DeckTest.golden());
        for (int i = 0; i < deck.size(); i++) {
            BufferedImage img = new BufferedImage(Canvas.W * 2, Canvas.H * 2, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(2, 2);
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, Canvas.W, Canvas.H);
            deck.get(i).draw(new G2Canvas(g), i + 1, deck.size());
            g.dispose();
            ImageIO.write(img, "png", new File(dir, String.format("slide%02d.png", i + 1)));
        }
        PptxExport.write(deck, new File(dir, "deck.pptx"));
    }
}
