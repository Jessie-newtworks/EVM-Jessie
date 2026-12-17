package org.evmtracker.present;

import org.apache.poi.sl.usermodel.Insets2D;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TextParagraph;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.xslf.usermodel.*;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Draws a slide as editable PowerPoint shapes: text boxes, rectangles and chart pictures. */
public class PptxCanvas implements Canvas {
    public static final String FONT = "Calibri";
    private final XMLSlideShow ppt;
    private final XSLFSlide slide;

    public PptxCanvas(XMLSlideShow ppt, XSLFSlide slide) { this.ppt = ppt; this.slide = slide; }

    @Override public void text(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align) {
        draw(x, y, w, h, s, size, bold, color, align, false);
    }
    @Override public void textTop(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align) {
        draw(x, y, w, h, s, size, bold, color, align, true);
    }
    private void draw(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align, boolean top) {
        if (s == null || s.isEmpty()) return;
        XSLFTextBox tb = slide.createTextBox();
        tb.setAnchor(new Rectangle2D.Double(x, y, w, h));
        tb.setInsets(new Insets2D(0, 0, 0, 0));
        tb.setWordWrap(true);
        tb.setVerticalAlignment(top ? VerticalAlignment.TOP : VerticalAlignment.MIDDLE);
        tb.clearText();
        for (String para : s.split("\n", -1)) {
            XSLFTextParagraph p = tb.addNewTextParagraph();
            p.setTextAlign(align == Align.LEFT ? TextParagraph.TextAlign.LEFT : align == Align.RIGHT ? TextParagraph.TextAlign.RIGHT : TextParagraph.TextAlign.CENTER);
            p.setLineSpacing(100.0);
            XSLFTextRun r = p.addNewTextRun();
            r.setText(para);
            r.setFontFamily(FONT);
            r.setFontSize(size);
            r.setBold(bold);
            r.setFontColor(color);
        }
    }

    @Override public void rect(double x, double y, double w, double h, Color fill, Color line) {
        shape(ShapeType.RECT, x, y, w, h, fill, line);
    }

    @Override public void ellipse(double x, double y, double w, double h, Color fill) {
        shape(ShapeType.ELLIPSE, x, y, w, h, fill, null);
    }

    private void shape(ShapeType t, double x, double y, double w, double h, Color fill, Color line) {
        XSLFAutoShape sh = slide.createAutoShape();
        sh.setShapeType(t);
        sh.setAnchor(new Rectangle2D.Double(x, y, w, h));
        sh.setFillColor(fill);
        if (line != null) { sh.setLineColor(line); sh.setLineWidth(0.75); } else sh.setLineColor(null);
    }

    @Override public void image(BufferedImage img, double x, double y, double w, double h) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            ImageIO.write(img, "png", bo);
            XSLFPictureData pd = ppt.addPicture(bo.toByteArray(), PictureData.PictureType.PNG);
            XSLFPictureShape pic = slide.createPicture(pd);
            pic.setAnchor(new Rectangle2D.Double(x, y, w, h));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
