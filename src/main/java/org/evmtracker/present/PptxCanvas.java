package org.evmtracker.present;

import org.apache.poi.sl.usermodel.Insets2D;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TextParagraph;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.xslf.usermodel.*;

import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.PresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFPresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFShapeProperties;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.chart.*;
import org.evmtracker.ui.Fmt;
import org.evmtracker.ui.LineChart;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Draws a slide as editable PowerPoint shapes: text boxes, rectangles and native PowerPoint charts. */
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

    /**
     * A native PowerPoint line chart built from the same series as the on-screen chart: sharp at any size, restyled
     * with PowerPoint's own chart tools, and its numbers are in the chart's data sheet (Edit Data). Horizontal
     * reference lines (BAC, 1.00) become dashed series; the axis range and money format follow the screen chart.
     */
    @Override public void chart(LineChart ch, double x, double y, double w, double h) {
        // one row per date across all series; a series without a value on a date leaves a gap
        TreeSet<Double> dates = new TreeSet<>();
        for (LineChart.Series s : ch.series) dates.addAll(s.points.keySet());
        if (dates.isEmpty()) return;
        Double[] cats = dates.toArray(new Double[0]);
        int n = cats.length;
        List<String> names = new ArrayList<>();
        List<Double[]> values = new ArrayList<>();
        List<Color> colors = new ArrayList<>();
        List<Boolean> dashed = new ArrayList<>();
        for (LineChart.Series s : ch.series) {
            Double[] v = new Double[n];
            for (int i = 0; i < n; i++) v[i] = s.points.get(cats[i]);
            names.add(s.name); values.add(v); colors.add(s.color); dashed.add(s.dashed);
        }
        for (LineChart.Level l : ch.levels) {
            Double[] v = new Double[n];
            java.util.Arrays.fill(v, l.value());
            names.add(l.label() != null ? l.label() : Fmt.idx(l.value()) + " = on plan");
            values.add(v); colors.add(l.color()); dashed.add(true);
        }

        XSLFChart chart = ppt.createChart();
        // the chart frame is placed in EMUs, not points
        double emu = org.apache.poi.util.Units.EMU_PER_POINT;
        slide.addChart(chart, new Rectangle2D.Double(x * emu, y * emu, w * emu, h * emu));
        chart.setTitleText(ch.title);
        chart.setTitleOverlay(false);
        chart.getFormattedTitle().getParagraph(0).addDefaultRunProperties().setFontSize(13.0);
        XDDFDateAxis bottom = chart.createDateAxis(AxisPosition.BOTTOM);
        bottom.setNumberFormat("mmm yyyy");
        bottom.setMajorTickMark(AxisTickMark.NONE);
        bottom.getOrAddTextProperties().setFontSize(9.0);
        XDDFValueAxis left = chart.createValueAxis(AxisPosition.LEFT);
        left.setCrosses(AxisCrosses.AUTO_ZERO);
        left.getOrAddTextProperties().setFontSize(9.0);
        left.getOrAddMajorGridProperties().setLineProperties(line(new Color(225, 225, 225), 0.5, false));
        left.setNumberFormat(ch.money ? "[>=1000000]$#,##0.0,,\"M\";[>=1000]$#,##0,\"K\";$#,##0" : "0.00");
        if (ch.range != null) {
            left.setMinimum(ch.range[0]);
            left.setMaximum(ch.range[1]);
        }

        XDDFLineChartData data = (XDDFLineChartData) chart.createData(ChartTypes.LINE, bottom, left);
        data.setVaryColors(false);
        XDDFDataSource<Double> cat = XDDFDataSourcesFactory.fromArray(cats, chart.formatRange(new CellRangeAddress(1, n, 0, 0)), 0);
        for (int s = 0; s < names.size(); s++) {
            XDDFNumericalDataSource<Double> val = XDDFDataSourcesFactory.fromArray(values.get(s), chart.formatRange(new CellRangeAddress(1, n, s + 1, s + 1)), s + 1);
            XDDFLineChartData.Series ser = (XDDFLineChartData.Series) data.addSeries(cat, val);
            ser.setTitle(names.get(s), chart.setSheetTitle(names.get(s), s + 1));
            ser.setSmooth(false);
            ser.setMarkerStyle(MarkerStyle.NONE);
            XDDFShapeProperties sp = new XDDFShapeProperties();
            sp.setLineProperties(line(colors.get(s), dashed.get(s) ? 1.25 : 2.0, dashed.get(s)));
            ser.setShapeProperties(sp);
        }
        chart.plot(data);
        chart.displayBlanksAs(DisplayBlanks.GAP);
        // Axis label formats of their own (POI links them to the data, which has none), and the dates in the data
        // sheet shown as dates.
        org.openxmlformats.schemas.drawingml.x2006.chart.CTPlotArea pa = chart.getCTChart().getPlotArea();
        for (org.openxmlformats.schemas.drawingml.x2006.chart.CTDateAx ax : pa.getDateAxArray()) ax.getNumFmt().setSourceLinked(false);
        for (org.openxmlformats.schemas.drawingml.x2006.chart.CTValAx ax : pa.getValAxArray()) ax.getNumFmt().setSourceLinked(false);
        for (org.openxmlformats.schemas.drawingml.x2006.chart.CTLineSer ls : pa.getLineChartArray(0).getSerArray())
            if (ls.getCat() != null && ls.getCat().isSetNumRef()) ls.getCat().getNumRef().getNumCache().setFormatCode("m/d/yyyy");
        XDDFChartLegend legend = chart.getOrAddLegend();
        legend.setPosition(LegendPosition.BOTTOM);
        legend.setOverlay(false);
    }

    private static XDDFLineProperties line(Color c, double width, boolean dash) {
        XDDFLineProperties lp = new XDDFLineProperties();
        lp.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(new byte[]{(byte) c.getRed(), (byte) c.getGreen(), (byte) c.getBlue()})));
        lp.setWidth(width);
        if (dash) lp.setPresetDash(new XDDFPresetLineDash(PresetLineDash.DASH));
        return lp;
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
