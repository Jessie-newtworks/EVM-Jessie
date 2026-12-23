package org.evmtracker.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;

/** Shows a LineChart, with the value under the pointer as a tooltip. */
final class LineChartPanel extends JComponent {
    private LineChart chart;
    LineChartPanel() { ToolTipManager.sharedInstance().registerComponent(this); }
    void setChart(LineChart c) { chart = c; repaint(); }
    @Override protected void paintComponent(Graphics g) { if (chart != null) chart.draw((Graphics2D) g, 0, 0, getWidth(), getHeight()); }
    @Override public String getToolTipText(MouseEvent e) { return chart == null ? null : chart.tip(e.getX(), e.getY()); }
}
