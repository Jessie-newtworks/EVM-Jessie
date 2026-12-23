package org.evmtracker.ui;

import org.junit.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.Assert.*;

public class LineChartTest {
    private static LineChart money(double... values) {
        LineChart ch = new LineChart("Test");
        LineChart.Series s = ch.series("AC (actual)", Color.RED, false);
        for (int i = 0; i < values.length; i++) s.add(46200 + 7 * i, values[i]);
        ch.axisFormat = new Charts.CompactMoney();
        ch.tipFormat = new DecimalFormat("$#,##0");
        ch.money = true;
        return ch;
    }
    private static LineChartPanel shown(LineChart ch, BufferedImage img) {
        LineChartPanel p = new LineChartPanel();
        p.setSize(img.getWidth(), img.getHeight());
        p.setChart(ch);
        Graphics2D g = img.createGraphics();
        p.paint(g);
        g.dispose();
        return p;
    }

    @Test public void hoveringALineShowsItsValue() {
        BufferedImage img = new BufferedImage(600, 340, BufferedImage.TYPE_INT_RGB);
        LineChartPanel p = shown(money(0, 500000, 1200000), img);
        Set<String> tips = new TreeSet<>();
        for (int x = 0; x < 600; x += 4) for (int y = 0; y < 340; y += 4) {
            String t = p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
            if (t != null) tips.add(t);
        }
        assertEquals(3, tips.size());
        assertTrue(tips.toString(), tips.contains("AC (actual)  ·  " + Fmt.date(46207) + "  ·  $500,000"));
        assertNull(p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED, 0, 0, 2, 2, 0, false)));
    }

    /** $1.25M would be labeled $1.2M: every gridline's label must be its exact value. */
    @Test public void axisLabelsAreExact() {
        Charts.CompactMoney f = new Charts.CompactMoney();
        for (double top = 900; top < 5e8; top *= 1.13)
            for (int lines = 3; lines <= 12; lines++) {
                double st = LineChart.step(top, lines);
                for (double v = 0; v <= top; v += st) {
                    String s = f.format(v).replaceAll("[$,]", "");
                    double unit = s.endsWith("B") ? 1e9 : s.endsWith("M") ? 1e6 : s.endsWith("K") ? 1e3 : 1;
                    assertEquals(top + " / " + lines, v, Double.parseDouble(s.replaceAll("[KMB]", "")) * unit, st * 1e-6);
                }
            }
    }

    @Test public void emptyAndFlatChartsDraw() {
        for (LineChart ch : new LineChart[]{money(), money(0), money(0, 0, 0), money(-5000, 2000)}) {
            BufferedImage img = new BufferedImage(600, 340, BufferedImage.TYPE_INT_RGB);
            shown(ch, img);
            assertEquals(Color.WHITE.getRGB(), img.getRGB(1, 1));
        }
    }
}
