package com.github.TKnudsen.infoVis.view.tools;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Path2D;

/**
 * Fixed arrow geometry reference for rendering compatibility checks.
 *
 * @version 1.0
 * @since 2026-10-16
 */
final class ArrowRenderingReference {

	private ArrowRenderingReference() {
	}

	public static void drawArrow(Graphics2D g2, float x, float y, float arrowLength, float arrowRatio,
			float angleDegrees) {
		if (g2 == null)
			return;
		requireArrowGeometry(arrowLength, arrowRatio);

		final float waistFactor = 0.5f;

		Stroke stroke = g2.getStroke();
		float lineWidth = stroke instanceof BasicStroke ? ((BasicStroke) stroke).getLineWidth() : 1f;
		float tipInset = x - lineWidth * 0.5f / arrowRatio;

		float waistX = x - arrowLength * 0.5f;
		float waistOffsetY = arrowRatio * arrowLength * 0.5f * waistFactor;
		float arrowWidth = arrowRatio * arrowLength;

		float tailX = tipInset - arrowLength;
		float tailTopY = y - arrowWidth;
		float tailBottomY = y + arrowWidth;
		float pinchX = tipInset - arrowLength * 0.75f;

		double[] tailTop = rotateAroundPoint(tailX, tailTopY, x, y, angleDegrees);
		double[] tip = rotateAroundPoint(x, y, x, y, angleDegrees);
		double[] waistTop = rotateAroundPoint(waistX, y - waistOffsetY, x, y, angleDegrees);
		double[] tailBottom = rotateAroundPoint(tailX, tailBottomY, x, y, angleDegrees);
		double[] waistBottom = rotateAroundPoint(waistX, y + waistOffsetY, x, y, angleDegrees);
		double[] pinch = rotateAroundPoint(pinchX, y, x, y, angleDegrees);

		Path2D.Float path = new Path2D.Float();
		path.moveTo(tailTop[0], tailTop[1]);
		path.quadTo(waistTop[0], waistTop[1], tip[0], tip[1]);
		path.quadTo(waistBottom[0], waistBottom[1], tailBottom[0], tailBottom[1]);
		path.lineTo(pinch[0], pinch[1]);
		path.lineTo(tailTop[0], tailTop[1]);

		g2.fill(path);
	}

	public static void drawArrow(Graphics2D g2, float x, float y, float arrowLength, float arrowRatio,
			float angleDegrees, float shaftLength) {
		if (g2 == null)
			return;
		requireArrowGeometry(arrowLength, arrowRatio);

		double angleRad = Math.toRadians(angleDegrees);
		float shaftStartX = x - (float) (Math.cos(angleRad) * shaftLength);
		float shaftStartY = y - (float) (Math.sin(angleRad) * shaftLength);

		DisplayTools.drawLine(g2, shaftStartX, shaftStartY, x, y);
		drawArrow(g2, x, y, arrowLength, arrowRatio, angleDegrees);
	}

	public static void drawCurvedArrow(Graphics2D g2, float x1, float y1, float x2, float y2, float curveRate,
			float arrowLength, float arrowBreadthRatio, String label) {
		if (g2 == null)
			return;
		requireArrowGeometry(arrowLength, arrowBreadthRatio);

		final Stroke oldStroke = g2.getStroke();
		try {
			if (oldStroke instanceof BasicStroke) {
				BasicStroke s = (BasicStroke) oldStroke;
				g2.setStroke(new BasicStroke(s.getLineWidth(), BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
						s.getMiterLimit(), s.getDashArray(), s.getDashPhase()));
			}

			float distance = (float) Math.hypot(x2 - x1, y2 - y1);
			float midX = (x1 + x2) * 0.5f;
			float midY = (y1 + y2) * 0.5f;

			// Direction from p1 to p2, then rotated 90 degrees to bow the control
			// point sideways by curveRate * distance.
			float direction = (float) Math.atan2(y2 - y1, x2 - x1);
			float controlX = (float) (midX + Math.cos(direction - Math.PI * 0.5) * distance * curveRate);
			float controlY = (float) (midY + Math.sin(direction - Math.PI * 0.5) * distance * curveRate);

			if (label != null)
				g2.drawString(label, controlX, controlY);

			float endDirection = (float) Math.atan2(controlY - y2, controlX - x2);
			float endDirectionDegrees = endDirection * 180f / (float) Math.PI;
			drawArrow(g2, x2, y2, arrowLength, arrowBreadthRatio, -(180 - endDirectionDegrees));

			// Shorten the curve's own end point by arrowLength so it doesn't poke
			// out past the arrowhead drawn on top of it.
			float curveEndX = (float) (x2 + Math.cos(endDirection) * arrowLength);
			float curveEndY = (float) (y2 + Math.sin(endDirection) * arrowLength);

			Path2D.Float path = new Path2D.Float();
			path.moveTo(x1, y1);
			path.quadTo(controlX, controlY, curveEndX, curveEndY);
			g2.draw(path);
		} finally {
			g2.setStroke(oldStroke);
		}
	}

	private static void requireArrowGeometry(float arrowLength, float arrowRatio) {
		if (!(arrowLength > 0) || !Float.isFinite(arrowLength))
			throw new IllegalArgumentException("arrowLength must be finite and > 0: " + arrowLength);
		if (!(arrowRatio > 0) || !Float.isFinite(arrowRatio))
			throw new IllegalArgumentException("arrowRatio must be finite and > 0: " + arrowRatio);
	}

	private static double[] rotateAroundPoint(double px, double py, double cx, double cy, double angleDegrees) {
		double radius = Math.hypot(px - cx, py - cy);
		double angle = Math.toRadians(angleDegrees) + Math.atan2(py - cy, px - cx);
		return new double[] { cx + radius * Math.cos(angle), cy + radius * Math.sin(angle) };
	}
}
