/*
 * LayoutAnalyzer
 *
 * Copyright (c) 2015-2015 Marco Hutter - http://www.javagl.de
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */
package com.github.TKnudsen.infoVis.view.panels.layout.forces;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Methods to compute disjoining movements between intervals and rectangles. A
 * revised reimplementation of {@code computeMinDisjoinMovement} from javagl's
 * own LayoutAnalyzer (see the license header above).
 *
 * @version 1.0
 * @since 2026
 */
public class Disjoins {

	/**
	 * @return the minimum movement to add to interval 0 so that the two intervals
	 *         are disjoint
	 */
	public static double computeMinDisjoinMovement(double min0, double max0, double min1, double max1) {
		if (max0 < min1)
			return 0;
		if (min0 > max1)
			return 0;

		double dxL = min1 - max0;
		double dxR = max1 - min0;
		return Math.abs(dxL) < Math.abs(dxR) ? dxL : dxR;
	}

	/**
	 * @param result the point to store the result in; a new point is created if
	 *               null
	 * @return the minimum movement to add to rectangle 0 so that the two rectangles
	 *         are disjoint
	 */
	public static Point2D computeMinDisjoinMovement(Rectangle2D rectangle0, Rectangle2D rectangle1, Point2D result) {
		return computeMinDisjoinMovement(rectangle0.getMinX(), rectangle0.getMaxX(), rectangle0.getMinY(),
				rectangle0.getMaxY(), rectangle1.getMinX(), rectangle1.getMaxX(), rectangle1.getMinY(),
				rectangle1.getMaxY(), result);
	}

	private static Point2D computeMinDisjoinMovement(double minX0, double maxX0, double minY0, double maxY0,
			double minX1, double maxX1, double minY1, double maxY1, Point2D result) {
		if (result == null)
			result = new Point2D.Double();

		double dx = computeMinDisjoinMovement(minX0, maxX0, minX1, maxX1);
		double dy = computeMinDisjoinMovement(minY0, maxY0, minY1, maxY1);
		result.setLocation(dx, dy);
		return result;
	}

	private Disjoins() {
	}
}
