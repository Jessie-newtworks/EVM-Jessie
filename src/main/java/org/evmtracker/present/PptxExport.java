package org.evmtracker.present;

import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;

import java.awt.Dimension;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Writes slides to a 16:9 PowerPoint file with editable text and chart pictures. */
public final class PptxExport {
    private PptxExport() {}

    public static void write(List<Deck.Slide> slides, File out) throws IOException {
        File tmp = new File(out.getAbsoluteFile().getParentFile(), "." + out.getName() + ".saving");
        XMLSlideShow ppt = new XMLSlideShow();
        try {
            ppt.setPageSize(new Dimension(Canvas.W, Canvas.H));
            int i = 0;
            for (Deck.Slide s : slides) {
                XSLFSlide slide = ppt.createSlide();
                s.draw(new PptxCanvas(ppt, slide), ++i, slides.size());
            }
            OutputStream os = new FileOutputStream(tmp);
            try { ppt.write(os); } finally { os.close(); }
        } finally {
            ppt.close();
        }
        try {
            Files.move(tmp.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
    }
}
