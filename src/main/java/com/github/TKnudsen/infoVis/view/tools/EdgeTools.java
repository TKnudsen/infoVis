package com.github.TKnudsen.infoVis.view.tools;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.QuadCurve2D;
import java.util.logging.Logger;

/**
 * Drawing a weighted, directed edge between two node shapes: shrinks the
 * line/curve's endpoints from each node's rectangle center toward the other
 * node (so edges meet a node's border, not its middle), maps edge weight to
 * alpha, and delegates the actual stroke to {@link
 * DisplayTools#drawCurvedArrow}, whose {@code curvature} parameter already
 * degrades to a straight arrow at {@code 0} -- one rendering path covers both
 * styles, rather than a separate straight-line branch.
 *
 * <p>
 * Generalizes geometry that {@code relation-discovery}'s {@code
 * BinGraphLayoutUtility} and another node-link view independently computed
 * for the same purpose.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
public class EdgeTools {

	private static final Logger LOGGER = Logger.getLogger(EdgeTools.class.getName());

	/**
	 * @param from        the source node's shape
	 * @param to          the target node's shape
	 * @param offsetRatio how far to shrink each endpoint from its node's center,
	 *                     relative to that node's own (width+height)/2 -- 0 meets
	 *                     at the centers, larger values stop further outside/inside
	 *                     the node's bounds
	 * @return {@code [x1, y1, x2, y2]}, the shrunk endpoints
	 */
	public static double[] calculateEdgePoints(Rectangle2D from, Rectangle2D to, double offsetRatio) {
		if (from == null || to == null) {
			LOGGER.warning("calculateEdgePoints: a rectangle was null");
			return new double[] { 0, 0, 0, 0 };
		}

		double cx1 = from.getCenterX();
		double cy1 = from.getCenterY();
		double cx2 = to.getCenterX();
		double cy2 = to.getCenterY();

		double dx = cx2 - cx1;
		double dy = cy2 - cy1;
		double distance = Math.hypot(dx, dy);
		if (distance == 0)
			return new double[] { cx1, cy1, cx2, cy2 };

		double ndx = dx / distance;
		double ndy = dy / distance;

		double offset1 = (from.getWidth() + from.getHeight()) * 0.25 * offsetRatio;
		double offset2 = (to.getWidth() + to.getHeight()) * 0.25 * offsetRatio;

		return new double[] { cx1 + ndx * offset1, cy1 + ndy * offset1, cx2 - ndx * offset2, cy2 - ndy * offset2 };
	}

	/**
	 * Draws one directed, weight-alpha'd edge between two node shapes.
	 *
	 * @param color       base edge color; its alpha is replaced by {@code weight}
	 * @param weight      in [0,1]; also drives the alpha of {@code color}
	 * @param curvature   bow of the curve, as a ratio of the edge length; 0 draws
	 *                    a straight arrow
	 * @param arrowLength arrowhead length, in the same units as the node
	 *                    rectangles; zero draws the complete curve without an arrowhead
	 *                    (typically world/layout units, scaled by the
	 *                    caller, e.g. relative to panel or world size)
	 * @param label       drawn at the curve's control point if non-null
	 */
	public static void drawDirectedEdge(Graphics2D g2, Rectangle2D from, Rectangle2D to, double offsetRatio,
			Color color, double weight, double curvature, float arrowLength, float arrowBreadthRatio, String label) {
		double[] points = calculateEdgePoints(from, to, offsetRatio);

		float alpha = (float) Math.max(0, Math.min(1, weight));
		g2.setColor(ColorTools.setAlpha(color, alpha));

		if (arrowLength == 0) {
			double dx = points[2] - points[0], dy = points[3] - points[1];
			double controlX = (points[0] + points[2]) * 0.5 + dy * curvature;
			double controlY = (points[1] + points[3]) * 0.5 - dx * curvature;
			g2.draw(new QuadCurve2D.Double(points[0], points[1], controlX, controlY, points[2], points[3]));
			if (label != null) g2.drawString(label, (float) controlX, (float) controlY);
		} else {
			DisplayTools.drawCurvedArrow(g2, (float) points[0], (float) points[1], (float) points[2], (float) points[3],
					(float) curvature, arrowLength, arrowBreadthRatio, label);
		}
	}

	private EdgeTools() {
	}
}
