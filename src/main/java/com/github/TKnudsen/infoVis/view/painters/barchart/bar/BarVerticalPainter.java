package com.github.TKnudsen.infoVis.view.painters.barchart.bar;

import java.awt.Paint;
import java.awt.Point;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.tools.ToolTipTools;
import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.y.IYPositionEncoding;

/**
 * <p>
 * Paints a single vertical bar
 * </p>
 *
 * @version 2.05
 * @since 2016
 */
public class BarVerticalPainter extends BarPainter implements IYPositionEncoding {

	public BarVerticalPainter(Number value, Number minValue, Paint color) {
		super(value, minValue, color);
	}

	@Override
	protected Rectangle2D calculateBarRectangle() {
		IPositionEncodingFunction positionEncoding = getPositionEncodingFunction();

		if (positionEncoding == null)
			return null;

		double screenY = positionEncoding.apply(getValue());
		double minValueScreen = positionEncoding.apply(getMinValue());

		// Origin is the top edge of the bar; with the inverted Y axis a value above the baseline has the
		// smaller (upper) pixel, a value below it (negative, diverging) the larger. Take the smaller as the
		// top and the absolute distance as the height.
		double origin = Math.min(screenY, minValueScreen);
		Rectangle2D bar = new Rectangle2D.Double(getChartRectangle().getMinX(), origin, getChartRectangle().getWidth(),
				Math.abs(screenY - minValueScreen));

		return bar;
	}

	@Override
	public ChartPainter getTooltip(Point p) {
		if (!isToolTipping())
			return null;

		if (p == null)
			return null;

		return ToolTipTools.getTooltipForPositionMapping1D(p, p.getY(),
				getPositionEncodingFunction().inverseMapping(p.getY()), getChartRectangle());
	}

	@Override
	public void setYPositionEncodingFunction(IPositionEncodingFunction yPositionEncodingFunction) {
		this.setPositionEncodingFunction(yPositionEncodingFunction);
	}

}
