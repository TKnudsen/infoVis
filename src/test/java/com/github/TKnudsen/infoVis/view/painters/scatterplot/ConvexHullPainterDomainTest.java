package com.github.TKnudsen.infoVis.view.painters.scatterplot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunction;

/**
 * <p>Verifies hull overlays use their host's fixed coordinate domain and orientation.</p>
 * @version 1.0
 * @since 2026
 */
public class ConvexHullPainterDomainTest {

	/** A small hull must occupy its true colormap position without being stretched to the plot edges. */
	@Test
	public void preservesFixedDomainAndScreenYDirection() {
		List<Point2D> points = List.of(new Point2D.Double(0.2, 0.3), new Point2D.Double(0.4, 0.3),
				new Point2D.Double(0.2, 0.6));
		var painter = new ConvexHullPainter<Point2D, Integer>(points, point -> 0, Point2D::getX, Point2D::getY,
				group -> Color.RED, new PositionEncodingFunction(0, 1, 0d, 1d, false),
				new PositionEncodingFunction(0, 1, 0d, 1d, false));
		painter.setRectangle(new Rectangle2D.Float(0, 0, 200, 100));
		var hull = painter.getHullsByGroup().get(0);
		assertEquals(3, hull.size());
		assertTrue(hull.contains(new Point2D.Double(40, 30)));
		assertTrue(hull.contains(new Point2D.Double(80, 30)));
		assertTrue(hull.contains(new Point2D.Double(40, 60)));
		painter.setRectangle(new Rectangle2D.Float(10, 20, 100, 200));
		assertTrue(painter.getHullsByGroup().get(0).contains(new Point2D.Double(30, 80)));
	}
}
