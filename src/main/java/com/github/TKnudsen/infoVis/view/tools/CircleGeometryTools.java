package com.github.TKnudsen.infoVis.view.tools;

import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;

/**
 * Geometry of painters that are drawn as circles inside their rectangle. The
 * circle is centered in the rectangle and its diameter is the rectangle width.
 * 
 * @version 1.0
 * @since 2016
 */
public final class CircleGeometryTools {

	private CircleGeometryTools() {
	}

	/**
	 * @return the radius of the circle inscribed in the painter's rectangle, or 0
	 *         if the painter has no rectangle
	 */
	public static double radiusOf(ChartPainter painter) {
		Rectangle2D rectangle = painter.getRectangle();
		return rectangle == null ? 0 : rectangle.getWidth() * 0.5;
	}

	/**
	 * @return the circle inscribed in the painter's rectangle, or null if the
	 *         painter has no rectangle
	 */
	public static Ellipse2D circleOf(ChartPainter painter) {
		Rectangle2D rectangle = painter.getRectangle();
		if (rectangle == null)
			return null;
		double radius = rectangle.getWidth() * 0.5;
		return new Ellipse2D.Double(rectangle.getCenterX() - radius, rectangle.getCenterY() - radius, radius * 2,
				radius * 2);
	}
}
