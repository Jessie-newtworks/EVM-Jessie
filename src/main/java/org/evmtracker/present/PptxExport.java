package org.evmtracker.present;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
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
    private static final Logger LOG = LogManager.getLogger(PptxExport.class);

    public static void write(List<Deck.Slide> slides, File out) throws IOException {
        File tmp = new File(out.getAbsoluteFile().getParentFile(), "." + out.getName() + ".saving");
        boolean done = false;
        try {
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
            } catch (IOException atomicFailed) {
                LOG.warn("Could not replace " + out + " in one step (" + atomicFailed + "); replacing it directly");
                Files.move(tmp.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            done = true;
            LOG.info("Exported {} slide(s) to {}", slides.size(), out);
        } finally {
            if (!done && tmp.exists() && !tmp.delete()) LOG.warn("Could not remove the temporary file {}", tmp);
        }
    }
}
