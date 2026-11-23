package com.github.TKnudsen.infoVis.view.painters.barchart;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.github.TKnudsen.infoVis.view.painters.barchart.bar.BarHorizontalPainter;
import com.github.TKnudsen.infoVis.view.panels.barchart.BarChart;
import com.github.TKnudsen.infoVis.view.tools.Rectangle2DTools;
import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.x.IXPositionEncoding;

/**
 * <p>
 * Basic horizontal bar chart painter
 * </p>
 *
 * @version 2.05
 * @since 2016
 */
public class BarChartHorizontalPainter extends BarChartPainter implements IXPositionEncoding {

	public BarChartHorizontalPainter(double[] data, Color[] colors) {
		super(data, colors);
	}

	public BarChartHorizontalPainter(Number[] data, Color[] colors) {
		super(data, colors);
	}

	public BarChartHorizontalPainter(Collection<? extends Number> data, List<Color> colors) {
		super(data, colors);
	}

	@Override
	protected void initializeBarPainters() {
		this.barPainters = new ArrayList<>();

		if (data != null)
			for (int i = 0; i < data.size(); i++) {
				BarHorizontalPainter barPainter = new BarHorizontalPainter(data.get(i), getMinValue(), colors.get(i));

				barPainter.setXPositionEncodingFunction(getPositionEncodingFunction());
				barPainter.setFillBar(isFillBars());
				barPainter.setDrawBarOutlines(isDrawBarOutlines());
				barPainter.setLineStroke(getLineStroke());
				barPainter.setBackgroundPaint(null);

				barPainters.add(barPainter);
			}
	}

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);

		if (rectangle == null)
			return;

		double gridSpacing = getGridSpacing();
		if (Double.isNaN(gridSpacing)) {
			gridSpacing = Rectangle2DTools.calculateSpacingValue(getChartRectangle().getWidth(), getChartRectangle().getHeight(),
					barPainters.size(), barPainters.size(), BarChart.BARCHART_GRID_SPACING_RATIO);
			gridSpacing = Math.max(1.0, gridSpacing);
		}
		Rectangle2D[][] rectangleMatrix = Rectangle2DTools.createRectangleMatrix(getChartRectangle(), 1, barPainters.size(),
				(int)gridSpacing);

		if (rectangleMatrix != null)
			for (int i = 0; i < barPainters.size(); i++)
				barPainters.get(i).setRectangle(rectangleMatrix[0][i]);
	}

	@Override
	protected void updatePositionEncoding(Rectangle2D rectangle) {
		if (rectangle == null)
			return;

		this.getPositionEncodingFunction().setMinPixel(rectangle.getMinX());
		this.getPositionEncodingFunction().setMaxPixel(rectangle.getMaxX());
	}

	@Override
	public void setXPositionEncodingFunction(IPositionEncodingFunction xPositionEncodingFunction) {
		this.setPositionEncodingFunction(xPositionEncodingFunction);
	}

	@Override
	protected boolean isInvertedAxis() {
		return false;
	}

	@Override
	protected void drawBaseline(Graphics2D g2, double valueAxisPixel) {
		Rectangle2D rectangle = getChartRectangle();
		if (rectangle == null)
			return;
		// Stroke and paint are set by the base class; a horizontal chart draws a vertical baseline.
		g2.draw(new Line2D.Double(valueAxisPixel, rectangle.getMinY(), valueAxisPixel, rectangle.getMaxY()));
	}
}
