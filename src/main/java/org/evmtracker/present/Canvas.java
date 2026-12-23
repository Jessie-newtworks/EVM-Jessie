package org.evmtracker.present;

import org.evmtracker.ui.LineChart;

import java.awt.Color;
import java.awt.image.BufferedImage;

/**
 * Where a slide is drawn: the screen in present mode, or a PowerPoint slide. Coordinates are points on a
 * 960 × 540 slide (13.33 × 7.5 inches, 16:9).
 */
public interface Canvas {
    int W = 960, H = 540;
    enum Align { LEFT, CENTER, RIGHT }

    /** Text in a box, wrapped to its width and centred vertically. */
    void text(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align);
    /** Like {@link #text} but starting at the top of the box, for paragraphs of commentary. */
    void textTop(double x, double y, double w, double h, String s, double size, boolean bold, Color color, Align align);
    void rect(double x, double y, double w, double h, Color fill, Color line);
    void ellipse(double x, double y, double w, double h, Color fill);
    void image(BufferedImage img, double x, double y, double w, double h);
    /** A chart: drawn as vector graphics on screen, and as a native, editable chart in PowerPoint. */
    void chart(LineChart chart, double x, double y, double w, double h);
}
