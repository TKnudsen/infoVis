package com.github.TKnudsen.infoVis.view.painters.scatterplot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunction;

/**
 * <p>Checks butterfly overlays retain the host view's fixed domain and screen y direction.</p>
 * @version 1.0
 * @since 2026
 */
public class ButterflyHullsPainterDomainTest {

	/** Triangle coordinates retain their proper location rather than filling the entire plot. */
	@Test
	public void preservesFixedDomainAndResizing() {
		List<Point2D> points = List.of(new Point2D.Double(0.2, 0.3), new Point2D.Double(0.4, 0.3),
				new Point2D.Double(0.2, 0.6));
		var painter = new ButterflyHullsPainter<Point2D, Integer>(points, point -> 0, Point2D::getX, Point2D::getY,
				group -> Color.RED, new PositionEncodingFunction(0, 1, 0d, 1d, false),
				new PositionEncodingFunction(0, 1, 0d, 1d, false));
		painter.setRectangle(new Rectangle2D.Float(0, 0, 200, 100));
		assertNotNull(painter.getHullsByGroup().get(0));
		Rectangle2D bounds = painter.getHullsByGroup().get(0).getBounds2D();
		assertEquals(40, bounds.getMinX(), 0.00001);
		assertEquals(30, bounds.getMinY(), 0.00001);
		assertEquals(80, bounds.getMaxX(), 0.00001);
		assertEquals(60, bounds.getMaxY(), 0.00001);
		painter.setRectangle(new Rectangle2D.Float(10, 20, 100, 200));
		bounds = painter.getHullsByGroup().get(0).getBounds2D();
		assertEquals(30, bounds.getMinX(), 0.00001);
		assertEquals(80, bounds.getMinY(), 0.00001);
	}
	/** Pull moves only Bezier control points, toward the sample centroid by the configured fraction. */
	@Test
	public void inwardPullPreservesEndpointsAndIncreasesCurvature() {
		List<Point2D> points = List.of(new Point2D.Double(0, 0), new Point2D.Double(10, 0),
				new Point2D.Double(5, 10), new Point2D.Double(5, 0.1));
		var baseline = com.github.TKnudsen.infoVis.view.visualPrimitives.ButterflyShapeGenerator
				.generateButterflyHullShape(points, 0, 0.03, 0).getPathIterator(null);
		var pulled = com.github.TKnudsen.infoVis.view.visualPrimitives.ButterflyShapeGenerator
				.generateButterflyHullShape(points, 0, 0.03, 0.6).getPathIterator(null);
		double[] original = new double[6];
		double[] changed = new double[6];
		boolean bent = false;
		while (!baseline.isDone()) {
			int type = baseline.currentSegment(original);
			assertEquals(type, pulled.currentSegment(changed));
			if (type == java.awt.geom.PathIterator.SEG_QUADTO) {
				assertEquals(original[2], changed[2], 0);
				assertEquals(original[3], changed[3], 0);
				double before = Point2D.distance(original[0], original[1], 5, 2.525);
				double after = Point2D.distance(changed[0], changed[1], 5, 2.525);
				assertEquals(before * 0.4, after, 0.00001);
				bent |= before > 0.1;
			}
			baseline.next();
			pulled.next();
		}
		org.junit.Assert.assertTrue(bent);
	}

}
