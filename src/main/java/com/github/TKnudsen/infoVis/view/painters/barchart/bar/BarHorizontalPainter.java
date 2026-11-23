package com.github.TKnudsen.infoVis.view.painters.barchart.bar;

import java.awt.Paint;
import java.awt.Point;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.tools.ToolTipTools;
import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.x.IXPositionEncoding;

/**
 * <p>
 * Paints a single horizontal bar
 * </p>
 *
 * @version 2.05
 * @since 2016
 */
public class BarHorizontalPainter extends BarPainter implements IXPositionEncoding {

	public BarHorizontalPainter(Number value, Number minValue, Paint color) {
		super(value, minValue, color);
	}

	@Override
	protected Rectangle2D calculateBarRectangle() {
		IPositionEncodingFunction encodingFunction = getPositionEncodingFunction();

		if (encodingFunction == null)
			return null;

		double screenX = encodingFunction.apply(getValue());
		double minValueScreen = encodingFunction.apply(getMinValue());

		// Origin is the left edge of the bar; for a value below the baseline (negative, diverging) that is
		// the value pixel, otherwise the baseline pixel. Width is the absolute distance between them.
		double origin = Math.min(screenX, minValueScreen);
		Rectangle2D bar = new Rectangle2D.Double(origin, getChartRectangle().getMinY(),
				Math.abs(screenX - minValueScreen), getChartRectangle().getHeight());

		return bar;
	}

	@Override
	public ChartPainter getTooltip(Point p) {
		if (!isToolTipping())
			return null;

		if (p == null)
			return null;

		return ToolTipTools.getTooltipForPositionMapping1D(p, p.getX(),
				getPositionEncodingFunction().inverseMapping(p.getX()), getChartRectangle());
	}

	@Override
	public void setXPositionEncodingFunction(IPositionEncodingFunction xPositionEncodingFunction) {
		this.setPositionEncodingFunction(xPositionEncodingFunction);
	}

}
