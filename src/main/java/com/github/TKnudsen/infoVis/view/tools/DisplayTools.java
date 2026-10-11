package com.github.TKnudsen.infoVis.view.tools;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Objects;

/**
 * @version 2.07
 * @since 2016
 */
public class DisplayTools {

	private static final Font font = new Font("Tahoma", java.awt.Font.PLAIN, 12);

	private static final float[] dashPattern = { 3, 3 };
	static float[] lightDashPattern = { 2, 4 };

	public static Font getFont() {
		return font;
	}

	/**
	 * @return a defensive copy of the dash pattern; safe to mutate without
	 *         affecting shared state
	 */
	public static float[] getDashPattern() {
		return dashPattern.clone();
	}

	public final static BasicStroke dashedStroke = new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
			10.0f, dashPattern, 0);
	public final static BasicStroke thickDashedStroke = new BasicStroke(3.0f, BasicStroke.CAP_BUTT,
			BasicStroke.JOIN_MITER, 10.0f, dashPattern, 0);
	public final static BasicStroke mediumDashedStroke = new BasicStroke(2.0f, BasicStroke.CAP_BUTT,
			BasicStroke.JOIN_MITER, 10.0f, dashPattern, 0);
	public final static BasicStroke standardStroke = new BasicStroke(1);
	public final static BasicStroke standardDashedStroke = new BasicStroke(1.0f, BasicStroke.CAP_BUTT,
			BasicStroke.JOIN_MITER, 10.0f, dashPattern, 0);
	public final static BasicStroke standardLightDashedStroke = new BasicStroke(1.0f, BasicStroke.CAP_BUTT,
			BasicStroke.JOIN_MITER, 10.0f, lightDashPattern, 0);

	public final static BasicStroke mediumStroke = BasicStrokeTools.get(2);
	public final static BasicStroke thickStroke = BasicStrokeTools.get(3);
	public final static BasicStroke veryThickStroke = BasicStrokeTools.get(5);
	public final static BasicStroke ultraThickStroke = BasicStrokeTools.get(7);
	public final static BasicStroke megaThickStroke = BasicStrokeTools.get(9);

	/**
	 * Fastest version for integer-based drawing. Uses the current Graphics2D paint
	 * and avoids any allocations.
	 *
	 * @param g2   the Graphics2D context (non-null)
	 * @param x    center x-coordinate
	 * @param y    center y-coordinate
	 * @param r    diameter (not radius)
	 * @param fill true to fill, false to draw outline
	 */
	public static void drawPoint(Graphics2D g2, int x, int y, int r, boolean fill) {
		if (g2 == null)
			return;
		if (r <= 0)
			r = 1;

		final int radius = r >> 1; // divide by 2 efficiently
		final int topLeftX = x - radius;
		final int topLeftY = y - radius;

		if (fill)
			g2.fillOval(topLeftX, topLeftY, r, r);
		else
			g2.drawOval(topLeftX, topLeftY, r, r);
	}

	/**
	 * Draws a circle centered at the supplied float coordinates, using the current
	 * paint and stroke. Unlike the double overload, size is a diameter, matching
	 * the integer overload. Fractional and odd diameters retain their exact center.
	 *
	 * @param g2       the Graphics2D context; null produces no drawing
	 * @param centerX  center x-coordinate
	 * @param centerY  center y-coordinate
	 * @param diameter circle diameter, not radius; values <= 0 default to 1
	 * @param fill     true to fill the circle, false to draw its outline
	 */
	public static void drawPoint(Graphics2D g2, float centerX, float centerY, float diameter, boolean fill) {
		if (g2 == null)
			return;
		if (diameter <= 0)
			diameter = 1f;

		float radius = diameter * 0.5f;
		Ellipse2D.Float ellipse = new Ellipse2D.Float(centerX - radius, centerY - radius, diameter, diameter);
		if (fill)
			g2.fill(ellipse);
		else
			g2.draw(ellipse);
	}

	/**
	 * Convenience wrapper that temporarily applies the given paint. Use this for
	 * occasional colored points; for high-volume drawing, manage paint externally
	 * and call the version without paint.
	 * 
	 * @deprecated try to use the variant that does not handle color here. That can
	 *             be faster and typically color is better handled outside anyways.
	 *
	 * @param g2    the Graphics2D context (non-null)
	 * @param x     center x-coordinate
	 * @param y     center y-coordinate
	 * @param r     diameter (not radius)
	 * @param paint paint to use for this point (may be null)
	 * @param fill  true to fill, false to draw outline
	 */
	public static void drawPoint(Graphics2D g2, int x, int y, int r, Paint paint, boolean fill) {
		if (g2 == null)
			return;

		final Paint oldPaint = g2.getPaint();
		try {
			if (paint != null)
				g2.setPaint(paint);
			drawPoint(g2, x, y, r, fill);
		} finally {
			g2.setPaint(oldPaint);
		}
	}

	/**
	 * Default fast routine for drawing a point (circle) using the current
	 * Graphics2D paint and stroke. Designed for bulk drawing where paint is managed
	 * externally for performance.
	 *
	 * @param g2      the Graphics2D context (non-null)
	 * @param centerX the x-coordinate of the point center
	 * @param centerY the y-coordinate of the point center
	 * @param radius  the radius in pixels (values <= 0 default to 1)
	 * @param fill    true to fill the circle, false to draw only the outline
	 */
	public static void drawPoint(Graphics2D g2, double centerX, double centerY, double radius, boolean fill) {
		if (g2 == null)
			return;
		if (radius <= 0)
			radius = 1.0;

		// Ellipse2D.Double keeps center and radius consistent in double precision;
		// rounding centerX-radius and radius*2 to int separately (as g2.fillOval
		// requires) can shift the rendered center off centerX/centerY by up to
		// half a pixel independently on each axis.
		Ellipse2D.Double ellipse = new Ellipse2D.Double(centerX - radius, centerY - radius, radius * 2.0, radius * 2.0);

		if (fill)
			g2.fill(ellipse);
		else
			g2.draw(ellipse);
	}

	/**
	 * Convenience wrapper around
	 * {@link #drawPoint(Graphics2D, double, double, double, boolean)}. Temporarily
	 * sets the paint for this call and restores it afterwards. Use this for ad-hoc
	 * drawing; for high-volume rendering, manage the paint outside the loop and
	 * call the paint-less variant instead.
	 * 
	 * @deprecated try to use the variant that does not handle color here. That can
	 *             be faster and typically color is better handled outside anyways.
	 *
	 * @param g2      the Graphics2D context (non-null)
	 * @param centerX the x-coordinate of the point center
	 * @param centerY the y-coordinate of the point center
	 * @param radius  the radius in pixels (values <= 0 default to 1)
	 * @param paint   the paint to use for this point
	 * @param fill    true to fill the circle, false to draw only the outline
	 */
	public static void drawPoint(Graphics2D g2, double centerX, double centerY, double radius, Paint paint,
			boolean fill) {
		if (g2 == null)
			return;

		final Paint oldPaint = g2.getPaint();
		try {
			if (paint != null)
				g2.setPaint(paint);
			drawPoint(g2, centerX, centerY, radius, fill);
		} finally {
			g2.setPaint(oldPaint);
		}
	}

	/**
	 * Draws a rectangle outline while preserving fractional coordinates and sizes.
	 * 
	 * <p>
	 * Uses the supplied geometry directly for greater precision. For scalability
	 * with integer coordinates, use
	 * {@link #drawRectangle(Graphics2D, int, int, int, int)}.
	 * </p>
	 * 
	 * <p>
	 * Assumes the current paint is already set on the {@code Graphics2D} context.
	 * Use {@link #drawRectangle(Graphics2D, Rectangle2D, Paint)} if you want
	 * automatic paint handling.
	 * </p>
	 * 
	 * @param g2   the Graphics2D context (non-null)
	 * @param rect the rectangle to draw (non-null)
	 */
	public static void drawRectangle(Graphics2D g2, Rectangle2D rect) {
		if (g2 == null || rect == null)
			return;

		g2.draw(rect);
	}

	/**
	 * Draws a rectangle outline with integer geometry using the Java2D primitive,
	 * avoiding shape allocation for scalable rendering. Uses the current paint and
	 * stroke.
	 *
	 * @param g2     the Graphics2D context (non-null)
	 * @param x      left x-coordinate
	 * @param y      top y-coordinate
	 * @param width  rectangle width
	 * @param height rectangle height
	 */
	public static void drawRectangle(Graphics2D g2, int x, int y, int width, int height) {
		if (g2 != null)
			g2.drawRect(x, y, width, height);
	}

	/**
	 * Convenience wrapper for {@link #drawRectangle(Graphics2D, Rectangle2D)}.
	 * 
	 * <p>
	 * Temporarily applies the specified paint, draws the rectangle outline, and
	 * restores the previous paint even if rendering fails.
	 * </p>
	 * 
	 * @deprecated try to use the variant that does not handle color here. That can
	 *             be faster and typically color is better handled outside anyways.
	 * 
	 * @param g2    the Graphics2D context (non-null)
	 * @param rect  the rectangle to draw (non-null)
	 * @param paint the paint to apply temporarily (may be {@code null})
	 */
	public static void drawRectangle(Graphics2D g2, Rectangle2D rect, Paint paint) {
		if (g2 == null || rect == null)
			return;

		final Paint oldPaint = g2.getPaint();
		try {
			if (paint != null)
				g2.setPaint(paint);
			drawRectangle(g2, rect);
		} finally {
			g2.setPaint(oldPaint);
		}
	}

	/**
	 * Fills a rectangle while preserving fractional coordinates and sizes.
	 * 
	 * <p>
	 * Uses the supplied geometry directly for greater precision. For scalability
	 * with integer coordinates, use
	 * {@link #fillRectangle(Graphics2D, int, int, int, int)}.
	 * </p>
	 * 
	 * <p>
	 * Assumes the paint is already configured externally on the {@code Graphics2D}
	 * context. Use {@link #fillRectangle(Graphics2D, Rectangle2D, Paint)} for the
	 * version with automatic paint handling.
	 * </p>
	 * 
	 * @param g2   the Graphics2D context (non-null)
	 * @param rect the rectangle to fill (non-null)
	 */
	public static void fillRectangle(Graphics2D g2, Rectangle2D rect) {
		if (g2 == null || rect == null)
			return;

		g2.fill(rect);
	}

	/**
	 * Fills a rectangle with integer geometry using the Java2D primitive, avoiding
	 * shape allocation for scalable rendering. Uses the current paint.
	 *
	 * @param g2     the Graphics2D context (non-null)
	 * @param x      left x-coordinate
	 * @param y      top y-coordinate
	 * @param width  rectangle width
	 * @param height rectangle height
	 */
	public static void fillRectangle(Graphics2D g2, int x, int y, int width, int height) {
		if (g2 != null)
			g2.fillRect(x, y, width, height);
	}

	/**
	 * Convenience wrapper for {@link #fillRectangle(Graphics2D, Rectangle2D)}.
	 * 
	 * <p>
	 * Temporarily sets the provided paint, fills the rectangle, and restores the
	 * original paint even if rendering fails.
	 * </p>
	 * 
	 * @deprecated try to use the variant that does not handle color here. That can
	 *             be faster and typically color is better handled outside anyways.
	 * 
	 * @param g2    the Graphics2D context (non-null)
	 * @param rect  the rectangle to fill (non-null)
	 * @param paint the paint to apply temporarily (may be {@code null})
	 */
	public static void fillRectangle(Graphics2D g2, Rectangle2D rect, Paint paint) {
		if (g2 == null || rect == null)
			return;

		final Paint oldPaint = g2.getPaint();
		try {
			if (paint != null)
				g2.setPaint(paint);
			fillRectangle(g2, rect);
		} finally {
			g2.setPaint(oldPaint);
		}
	}

	/**
	 * Fastest general-purpose variant for drawing or filling arbitrary shapes.
	 * 
	 * <p>
	 * Performs exactly one rendering operation (fill or draw) depending on the
	 * {@code fill} flag. Does <b>not</b> modify paint or stroke.
	 * </p>
	 *
	 * <p>
	 * Use when the Graphics2D context already has the desired color/stroke
	 * configured (e.g., inside a tight rendering loop).
	 * </p>
	 *
	 * @param g2    the Graphics2D context (non-null)
	 * @param shape the shape to render (non-null)
	 * @param fill  if {@code true}, additionally fills the shape; the outline is
	 *              always stroked either way
	 */
	public static void drawShape(Graphics2D g2, Shape shape, boolean fill) {
		if (g2 == null || shape == null)
			return;

		if (fill)
			g2.fill(shape);
		g2.draw(shape);
	}

	/**
	 * Convenience wrapper that temporarily applies stroke and paint.
	 * 
	 * <p>
	 * Applies a stroke width and paint only for the duration of a single draw or
	 * fill operation, restoring the previous state afterward.
	 * </p>
	 *
	 * <p>
	 * The previous paint and stroke are restored even if rendering fails.
	 * </p>
	 *
	 * @param g2          the Graphics2D context (non-null)
	 * @param shape       the shape to draw or fill (non-null)
	 * @param fill        if {@code true}, fills the shape; otherwise, draws it
	 * @param strokeWidth stroke width to use for outlines (ignored for fills)
	 * @param color       paint color to use (may be {@code null})
	 */
	public static void drawShape(Graphics2D g2, Shape shape, boolean fill, float strokeWidth, Paint color) {
		if (g2 == null || shape == null)
			return;

		final Paint oldPaint = g2.getPaint();
		final Stroke oldStroke = g2.getStroke();
		try {
			g2.setStroke(BasicStrokeTools.get(strokeWidth));
			if (color != null)
				g2.setPaint(color);
			if (fill)
				g2.fill(shape);
			else
				g2.draw(shape);
		} finally {
			g2.setPaint(oldPaint);
			g2.setStroke(oldStroke);
		}
	}

	/**
	 * 
	 * @param g2   g2
	 * @param midX X
	 * @param midY Y
	 * @param size size
	 */
	public static void drawCross(Graphics2D g2, float midX, float midY, float size) {
		Objects.requireNonNull(g2);

		DisplayTools.drawLine(g2, midX - size, midY - size, midX + size, midY + size);
		DisplayTools.drawLine(g2, midX - size, midY + size, midX + size, midY - size);
	}

	/**
	 * @deprecated use float.
	 * @param g2   g2
	 * @param midX X
	 * @param midY Y
	 * @param size size
	 */
	public static void drawCross(Graphics2D g2, double midX, double midY, double size) {
		Objects.requireNonNull(g2);

		DisplayTools.drawLine(g2, midX - size, midY - size, midX + size, midY + size);
		DisplayTools.drawLine(g2, midX - size, midY + size, midX + size, midY - size);
	}

	/**
	 * Draws a line while preserving fractional endpoint coordinates.
	 *
	 * <p>
	 * Uses floating-point geometry for greater precision. For scalability with
	 * integer coordinates, use {@link #drawLine(Graphics2D, int, int, int, int)}.
	 * </p>
	 *
	 * <p>
	 * Assumes the paint and stroke are already set on the {@code Graphics2D}
	 * context. Use {@link #drawLine(Graphics2D, float, float, float, float, Paint)}
	 * for the version with temporary paint handling.
	 * </p>
	 *
	 * @param g2 the Graphics2D context (non-null)
	 * @param x1 start x-coordinate
	 * @param y1 start y-coordinate
	 * @param x2 end x-coordinate
	 * @param y2 end y-coordinate
	 */
	public static void drawLine(Graphics2D g2, float x1, float y1, float x2, float y2) {
		if (g2 == null)
			return;

		g2.draw(new Line2D.Float(x1, y1, x2, y2));
	}

	/**
	 * Draws a line with integer endpoints using the Java2D primitive, avoiding
	 * shape allocation for scalable rendering. Uses the current paint and stroke.
	 *
	 * @param g2 the Graphics2D context (non-null)
	 * @param x1 start x-coordinate
	 * @param y1 start y-coordinate
	 * @param x2 end x-coordinate
	 * @param y2 end y-coordinate
	 */
	public static void drawLine(Graphics2D g2, int x1, int y1, int x2, int y2) {
		if (g2 != null)
			g2.drawLine(x1, y1, x2, y2);
	}

	/**
	 * Convenience wrapper for
	 * {@link #drawLine(Graphics2D, float, float, float, float)}.
	 *
	 * <p>
	 * Temporarily applies the given paint, draws the line, and restores the
	 * previous paint even if rendering fails.
	 * </p>
	 *
	 * @param g2    the Graphics2D context (non-null)
	 * @param x1    start x-coordinate
	 * @param y1    start y-coordinate
	 * @param x2    end x-coordinate
	 * @param y2    end y-coordinate
	 * @param paint the paint to use temporarily (may be {@code null})
	 */
	public static void drawLine(Graphics2D g2, float x1, float y1, float x2, float y2, Paint paint) {
		if (g2 == null)
			return;

		final Paint oldPaint = g2.getPaint();
		try {
			if (paint != null)
				g2.setPaint(paint);
			drawLine(g2, x1, y1, x2, y2);
		} finally {
			g2.setPaint(oldPaint);
		}
	}

	/**
	 * Convenience wrapper for drawing a line with a temporary stroke and paint.
	 *
	 * <p>
	 * Temporarily applies the specified {@link Stroke} and {@link Paint} to the
	 * {@link Graphics2D} context, draws the line, and restores the previous state.
	 * The previous state is restored even if rendering fails.
	 * </p>
	 *
	 * <p>
	 * Internally delegates to the fractional-coordinate version
	 * {@link #drawLine(Graphics2D, float, float, float, float)}.
	 * </p>
	 *
	 * @param g2     the Graphics2D context (non-null)
	 * @param x1     start x-coordinate
	 * @param y1     start y-coordinate
	 * @param x2     end x-coordinate
	 * @param y2     end y-coordinate
	 * @param stroke the stroke to use temporarily (may be {@code null})
	 * @param paint  the paint to use temporarily (may be {@code null})
	 */
	public static void drawLine(Graphics2D g2, float x1, float y1, float x2, float y2, Stroke stroke, Paint paint) {
		if (g2 == null)
			return;

		final Paint oldPaint = g2.getPaint();
		final Stroke oldStroke = g2.getStroke();
		try {
			if (stroke != null)
				g2.setStroke(stroke);
			if (paint != null)
				g2.setPaint(paint);
			drawLine(g2, x1, y1, x2, y2);
		} finally {
			g2.setPaint(oldPaint);
			g2.setStroke(oldStroke);
		}
	}

	// Convenience wrapper for ad-hoc cases (rare)
	@Deprecated
	public static void drawLine(Graphics2D g2, Number x1, Number y1, Number x2, Number y2) {
		if (g2 == null)
			return;

		drawLine(g2, x1.floatValue(), y1.floatValue(), x2.floatValue(), y2.floatValue());
	}

	/**
	 * Convenience wrapper for Number inputs.
	 *
	 * <p>
	 * Delegates to the float-based version. Use only for infrequent or non-critical
	 * rendering; prefer the float version for performance.
	 * </p>
	 */
	@Deprecated
	public static void drawLine(Graphics2D g2, Number x1, Number y1, Number x2, Number y2, float strokeWidth,
			Paint paint) {
		if (g2 == null)
			return;
		drawLine(g2, x1.floatValue(), y1.floatValue(), x2.floatValue(), y2.floatValue(),
				BasicStrokeTools.get(strokeWidth), paint);
	}

	/**
	 * Convenience wrapper for Number parameters.
	 *
	 * <p>
	 * Converts coordinates to primitives and delegates to the optimized float-based
	 * version. Intended for non-critical or external API calls.
	 * </p>
	 */
	@Deprecated
	public static void drawLine(Graphics2D g2, Number x1, Number y1, Number x2, Number y2, Stroke stroke, Paint paint) {
		if (g2 == null)
			return;

		drawLine(g2, x1.floatValue(), y1.floatValue(), x2.floatValue(), y2.floatValue(), stroke, paint);
	}

//	/**
//	 * 
//	 * @param g2      g2
//	 * @param xPoints x
//	 * @param yPoints y
//	 * @param closed  if closed
//	 * @param fill    if fill
//	 */
//	public static void drawPath(Graphics2D g2, double[] xPoints, double[] yPoints, boolean closed, boolean fill) {
//		Objects.requireNonNull(g2);
//
//		GeneralPath filledPolygon = new GeneralPath(GeneralPath.WIND_EVEN_ODD, xPoints.length);
//
//		filledPolygon.moveTo(xPoints[0], yPoints[0]);
//		for (int index = 1; index < xPoints.length; index++) {
//			filledPolygon.lineTo(xPoints[index], yPoints[index]);
//		}
//		if (closed)
//			filledPolygon.closePath();
//
//		if (fill)
//			g2.fill(filledPolygon);
//
//		g2.draw(filledPolygon);
//	}

	/**
	 * Draws or fills a polygonal path while preserving double-precision
	 * coordinates.
	 *
	 * <p>
	 * Uses double-precision geometry without rounding for greater precision. For
	 * scalability with integer coordinates, use
	 * {@link #drawPath(Graphics2D, int[], int[], boolean, boolean)}.
	 * </p>
	 *
	 * @param g2      the Graphics2D context (non-null)
	 * @param xPoints array of x coordinates (non-null, same length as yPoints)
	 * @param yPoints array of y coordinates (non-null, same length as xPoints)
	 * @param closed  if true, closes the polygon automatically
	 * @param fill    if true, fills instead of drawing the outline
	 */
	public static void drawPath(Graphics2D g2, double[] xPoints, double[] yPoints, boolean closed, boolean fill) {
		if (g2 == null || xPoints == null || yPoints == null)
			return;

		final int n = Math.min(xPoints.length, yPoints.length);
		if (n < 2)
			return;

		Path2D.Double path = new Path2D.Double(Path2D.WIND_EVEN_ODD, n);
		path.moveTo(xPoints[0], yPoints[0]);
		for (int i = 1; i < n; i++)
			path.lineTo(xPoints[i], yPoints[i]);
		if (closed)
			path.closePath();
		if (fill)
			g2.fill(path);
		else
			g2.draw(path);
	}

	/**
	 * Draws or fills an integer-coordinate polygonal path using Java2D primitives.
	 * Uses the supplied arrays directly without allocating a path or converting
	 * coordinates, for scalable rendering. Uses the current paint and stroke.
	 * Filled paths are implicitly closed, even when closed is false.
	 *
	 * @param g2      the Graphics2D context (non-null)
	 * @param xPoints array of x coordinates (non-null, same length as yPoints)
	 * @param yPoints array of y coordinates (non-null, same length as xPoints)
	 * @param closed  if true, closes the outline
	 * @param fill    if true, fills instead of drawing the outline
	 */
	public static void drawPath(Graphics2D g2, int[] xPoints, int[] yPoints, boolean closed, boolean fill) {
		if (g2 == null || xPoints == null || yPoints == null)
			return;
		int n = Math.min(xPoints.length, yPoints.length);
		if (n < 2)
			return;
		if (fill)
			g2.fillPolygon(xPoints, yPoints, n);
		else if (closed)
			g2.drawPolygon(xPoints, yPoints, n);
		else
			g2.drawPolyline(xPoints, yPoints, n);
	}

//	/**
//	 * draws a Rectangle with rounded edges. a Cube. The background of this tricky
//	 * object consists of 7 single shapes, so you better don`t use semi-transparent
//	 * colors to omit pixel artifacts.
//	 * 
//	 * @param g2             g2
//	 * @param rect           rectangle
//	 * @param xArc           x
//	 * @param yArc           y
//	 * @param background     background color
//	 * @param surroundStroke stroke
//	 * @param surroundColor  color
//	 */
//	public static void drawCube(Graphics2D g2, Rectangle2D rect, double xArc, double yArc, Paint background,
//			BasicStroke surroundStroke, Paint surroundColor) {
//		Objects.requireNonNull(g2);
//
//		Paint c = g2.getPaint();
//		Stroke s = g2.getStroke();
//
//		// Ellipse2D...
//		RoundRectangle2D rr = new RoundRectangle2D.Double(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight(),
//				xArc, yArc);
//
//		if (background != null) {
//			g2.setPaint(background);
//			g2.fill(rr);
//		}
//
//		if (surroundColor != null)
//			g2.setPaint(surroundColor);
//		if (surroundStroke != null)
//			g2.setStroke(surroundStroke);
//		g2.draw(rr);
//
//		// write back
//		g2.setStroke(s);
//		g2.setPaint(c);
//	}

	/**
	 * Fastest variant for drawing a rounded rectangle ("cube") with optional
	 * background and stroke.
	 *
	 * <p>
	 * Reuses a thread-local {@link RoundRectangle2D.Double} to avoid heap allocation
	 * and restores paint and stroke even if rendering fails. Designed for
	 * high-frequency rendering loops.
	 * </p>
	 *
	 * @param g2             Graphics2D context (non-null)
	 * @param rect           rectangle bounds (non-null)
	 * @param xArc           horizontal arc width
	 * @param yArc           vertical arc height
	 * @param background     fill paint (may be {@code null})
	 * @param surroundStroke outline stroke (may be {@code null})
	 * @param surroundColor  outline paint; {@code null} retains the current paint, including
	 *                       the background paint if a fill was requested
	 */
	public static void drawCube(Graphics2D g2, Rectangle2D rect, double xArc, double yArc, Paint background,
			Stroke surroundStroke, Paint surroundColor) {
		if (g2 == null || rect == null)
			return;

		RoundRectangle2D.Double rr = THREAD_LOCAL_ROUND_RECT.get();
		rr.setRoundRect(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight(), xArc, yArc);

		final Paint oldPaint = g2.getPaint();
		final Stroke oldStroke = g2.getStroke();
		try {
			if (background != null) {
				g2.setPaint(background);
				g2.fill(rr);
			}
			if (surroundColor != null)
				g2.setPaint(surroundColor);
			if (surroundStroke != null)
				g2.setStroke(surroundStroke);
			g2.draw(rr);
		} finally {
			g2.setPaint(oldPaint);
			g2.setStroke(oldStroke);
		}
	}

	// Thread-local reusable shape to avoid per-call allocation
	private static final ThreadLocal<RoundRectangle2D.Double> THREAD_LOCAL_ROUND_RECT = ThreadLocal
			.withInitial(RoundRectangle2D.Double::new);

//	/**
//	 * 
//	 * @param g2        g2
//	 * @param x         x
//	 * @param y         y
//	 * @param width     width
//	 * @param height    height
//	 * @param arcWidth  arc width
//	 * @param arcHeight arc height
//	 * @param color     color
//	 */
//	public static void drawRoundRect(Graphics2D g2, int x, int y, int width, int height, int arcWidth, int arcHeight,
//			Paint color) {
//		Objects.requireNonNull(g2);
//
//		Paint c = g2.getPaint();
//		Stroke s = g2.getStroke();
//
//		g2.setPaint(color);
//		g2.setStroke(standardStroke);
//		g2.fillRoundRect(x, y, width, height, arcWidth, arcHeight);
//		g2.drawRoundRect(x, y, width, height, arcWidth, arcHeight);
//
//		// write back
//		g2.setStroke(s);
//		g2.setPaint(c);
//	}

	/**
	 * Fastest variant for drawing and filling a rounded rectangle.
	 *
	 * <p>
	 * Avoids per-call allocations and conditional state changes to minimize Java2D
	 * pipeline stalls. Designed for use inside high-frequency render loops.
	 * </p>
	 *
	 * @param g2        the Graphics2D context (non-null)
	 * @param x         x-coordinate of the top-left corner
	 * @param y         y-coordinate of the top-left corner
	 * @param width     rectangle width
	 * @param height    rectangle height
	 * @param arcWidth  horizontal corner arc width
	 * @param arcHeight vertical corner arc height
	 * @param paint     paint to use for fill and stroke (may be {@code null})
	 * @param fill      whether to fill the shape before drawing its outline
	 * @param stroke    stroke for the outline (may be {@code null})
	 */
	public static void drawRoundRect(Graphics2D g2, int x, int y, int width, int height, int arcWidth, int arcHeight,
			Paint paint, boolean fill, Stroke stroke) {
		if (g2 == null)
			return;

		final Paint oldPaint = g2.getPaint();
		final Stroke oldStroke = g2.getStroke();
		try {
			if (paint != null)
				g2.setPaint(paint);
			if (stroke != null)
				g2.setStroke(stroke);
			if (fill)
				g2.fillRoundRect(x, y, width, height, arcWidth, arcHeight);
			g2.drawRoundRect(x, y, width, height, arcWidth, arcHeight);
		} finally {
			g2.setPaint(oldPaint);
			g2.setStroke(oldStroke);
		}
	}

//	/**
//	 * paints a button-like primitive.
//	 * 
//	 * @param g2      g2
//	 * @param centerX x
//	 * @param centerY y
//	 * @param radius  r
//	 */
//	public static void drawButton(Graphics2D g2, int centerX, int centerY, int radius) {
//		Objects.requireNonNull(g2);
//
//		Stroke s = g2.getStroke();
//		Paint c = g2.getPaint();
//
//		drawPoint(g2, centerX, centerY, radius, Color.WHITE, true);
//		drawPoint(g2, centerX, centerY, radius + 1, Color.LIGHT_GRAY, false);
//		drawLine(g2, centerX - radius / 3.0, centerY, centerX + radius / 3.0, centerY);
//
//		g2.setStroke(BasicStrokeTools.get(2));
//		g2.setColor(Color.LIGHT_GRAY);
//
//		g2.setPaint(c);
//		g2.setStroke(s);
//	}

	/**
	 * Fastest version of a simple button-like primitive.
	 *
	 * <p>
	 * Draws a filled circle with a subtle light-gray border and a horizontal line
	 * (as a visual accent). Designed for high-frequency rendering or lightweight UI
	 * primitives.
	 * </p>
	 *
	 * <p>
	 * Restores paint and stroke even if rendering fails. Uses integer
	 * rasterization for speed and predictable pixel alignment.
	 * </p>
	 *
	 * @param g2      the Graphics2D context (non-null)
	 * @param centerX x-coordinate of the button center
	 * @param centerY y-coordinate of the button center
	 * @param radius  button radius (in pixels)
	 */
	public static void drawButton(Graphics2D g2, int centerX, int centerY, int radius) {
		if (g2 == null)
			return;

		final int diameter = radius * 2;
		final int left = centerX - radius;
		final int top = centerY - radius;
		final int lineHalf = radius / 3;
		final Paint oldPaint = g2.getPaint();
		final Stroke oldStroke = g2.getStroke();
		try {
			g2.setPaint(Color.WHITE);
			g2.fillOval(left, top, diameter, diameter);
			g2.setPaint(Color.LIGHT_GRAY);
			g2.setStroke(BasicStrokeTools.get(1f));
			g2.drawOval(left, top, diameter, diameter);
			g2.drawLine(centerX - lineHalf, centerY, centerX + lineHalf, centerY);
		} finally {
			g2.setPaint(oldPaint);
			g2.setStroke(oldStroke);
		}
	}

//	/**
//	 * 
//	 * @param g2    g2
//	 * @param text  text
//	 * @param x     x
//	 * @param y     y
//	 * @param angle angle
//	 */
//	public static void drawRotatedString(Graphics2D g2, String text, float x, float y, double angle) {
//		Objects.requireNonNull(g2);
//
//		AffineTransform old = g2.getTransform();
//		AffineTransform rotate = AffineTransform.getRotateInstance(angle, x, y);
//		g2.transform(rotate);
//		g2.drawString(text, x, y);
//		g2.setTransform(old);
//	}

	/**
	 * Fastest version for drawing a rotated string.
	 *
	 * <p>
	 * Saves the current transform and restores it even if rendering fails.
	 * Designed for high-frequency text rendering (axis
	 * labels, tick marks, etc.).
	 * </p>
	 *
	 * @param g2    the Graphics2D context (non-null)
	 * @param text  the string to draw (may be empty)
	 * @param x     the x-coordinate of the rotation anchor
	 * @param y     the y-coordinate of the rotation anchor
	 * @param angle the rotation angle in radians
	 */
	public static void drawRotatedString(Graphics2D g2, String text, float x, float y, double angle) {
		if (g2 == null || text == null || text.isEmpty())
			return;

		// Trivial fast path: no rotation
		if (angle == 0.0) {
			g2.drawString(text, x, y);
			return;
		}

		final AffineTransform oldTransform = g2.getTransform();
		try {
			g2.rotate(angle, x, y);
			g2.drawString(text, x, y);
		} finally {
			g2.setTransform(oldTransform);
		}
	}

//	/**
//	 * creates a diamond shape
//	 * 
//	 * @param centerX x
//	 * @param centerY y
//	 * @param width   width
//	 * @param height  height
//	 * @return the path 2d
//	 */
//	public static Path2D.Double createDiamond(double centerX, double centerY, double width, double height) {
//		Path2D.Double diamond = new Path2D.Double();
//
//		diamond.moveTo(centerX - width * 0.5, centerY - height * 0.5 + height / 2);
//		diamond.lineTo(centerX - width * 0.5 + width / 2, centerY - height * 0.5);
//		diamond.lineTo(centerX - width * 0.5 + width, centerY - height * 0.5 + height / 2);
//		diamond.lineTo(centerX - width * 0.5 + width / 2, centerY - height * 0.5 + height);
//		diamond.closePath();
//
//		return diamond;
//	}

	/**
	 * Creates a diamond-shaped {@link Path2D.Float} centered at the given position.
	 *
	 * <p>
	 * This variant minimizes arithmetic and object allocation cost. It uses
	 * single-precision math for better performance during bulk rendering and
	 * constructs the shape directly in path coordinates without intermediate
	 * expressions.
	 * </p>
	 *
	 * <p>
	 * Designed for scenarios where many small glyphs (e.g. scatter plot points)
	 * need to be generated or drawn efficiently.
	 * </p>
	 *
	 * @param centerX x-coordinate of the diamond's center
	 * @param centerY y-coordinate of the diamond's center
	 * @param width   total width of the diamond
	 * @param height  total height of the diamond
	 * @return a {@link Path2D.Float} representing the diamond
	 */
	public static Path2D.Float createDiamond(float centerX, float centerY, float width, float height) {
		final float halfW = width * 0.5f;
		final float halfH = height * 0.5f;

		final float leftX = centerX - halfW;
		final float rightX = centerX + halfW;
		final float topY = centerY - halfH;
		final float bottomY = centerY + halfH;

		Path2D.Float diamond = new Path2D.Float(Path2D.WIND_EVEN_ODD, 4);
		diamond.moveTo(centerX, topY); // Top
		diamond.lineTo(rightX, centerY); // Right
		diamond.lineTo(centerX, bottomY); // Bottom
		diamond.lineTo(leftX, centerY); // Left
		diamond.closePath();

		return diamond;
	}

	/**
	 * Draws a solid, filled arrowhead-shaped glyph whose tip sits at
	 * {@code (x, y)}.
	 *
	 * <p>
	 * The shape is built pointing in the negative-x direction (left) and then
	 * rotated in place around its tip by {@code angleDegrees} (clockwise, screen
	 * coordinates). Fills using the current paint of {@code g2}. For a custom
	 * stroke, the arrowhead inset uses a nominal width of one pixel.
	 * </p>
	 *
	 * @param g2           the Graphics2D context (non-null)
	 * @param x            x-coordinate of the arrow's tip
	 * @param y            y-coordinate of the arrow's tip
	 * @param arrowLength  length of the arrow from tip to tail
	 * @param arrowRatio   ratio of arrow breadth to length; 0.5 is a reasonable
	 *                     starting point
	 * @param angleDegrees rotation of the arrow around its tip, in degrees
	 */
	public static void drawArrow(Graphics2D g2, float x, float y, float arrowLength, float arrowRatio,
			float angleDegrees) {
		if (g2 == null)
			return;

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

	/**
	 * Draws a complete straight arrow: a shaft ending at {@code (x, y)}, plus a
	 * {@link #drawArrow(Graphics2D, float, float, float, float, float) head} at the
	 * same point. The shaft runs backward from the tip along the same direction as
	 * the head, so the two form a single visual arrow.
	 *
	 * @param g2           the Graphics2D context (non-null)
	 * @param x            x-coordinate of the arrow's tip
	 * @param y            y-coordinate of the arrow's tip
	 * @param arrowLength  length of the head, from tip to tail
	 * @param arrowRatio   ratio of head breadth to length; 0.5 is a reasonable
	 *                     starting point
	 * @param angleDegrees rotation of the arrow around its tip, in degrees
	 * @param shaftLength  length of the shaft, drawn from the tip backward
	 */
	public static void drawArrow(Graphics2D g2, float x, float y, float arrowLength, float arrowRatio,
			float angleDegrees, float shaftLength) {
		if (g2 == null)
			return;

		double angleRad = Math.toRadians(angleDegrees);
		float shaftStartX = x - (float) (Math.cos(angleRad) * shaftLength);
		float shaftStartY = y - (float) (Math.sin(angleRad) * shaftLength);

		drawLine(g2, shaftStartX, shaftStartY, x, y);
		drawArrow(g2, x, y, arrowLength, arrowRatio, angleDegrees);
	}

	/**
	 * Draws a quadratic-curve arrow from {@code (x1, y1)} to {@code (x2, y2)},
	 * bowed sideways by {@code curveRate}, with a filled {@link #drawArrow}
	 * arrowhead at the end point. Optionally labels the curve at its control point.
	 * Custom strokes are preserved; BasicStroke caps and joins are temporarily
	 * adjusted for the curve and restored even if rendering fails.
	 *
	 * @param g2                the Graphics2D context (non-null)
	 * @param x1                x-coordinate of the curve's start
	 * @param y1                y-coordinate of the curve's start
	 * @param x2                x-coordinate of the curve's end (and the arrowhead's
	 *                          tip)
	 * @param y2                y-coordinate of the curve's end (and the arrowhead's
	 *                          tip)
	 * @param curveRate         how far the curve bows away from the straight line
	 *                          between the two points, as a fraction of their
	 *                          distance; 0 draws a straight line
	 * @param arrowLength       length of the arrowhead
	 * @param arrowBreadthRatio ratio of arrowhead breadth to length; 0.5 is a
	 *                          reasonable starting point
	 * @param label             optional label drawn at the curve's control point
	 *                          (may be {@code null})
	 */
	public static void drawCurvedArrow(Graphics2D g2, float x1, float y1, float x2, float y2, float curveRate,
			float arrowLength, float arrowBreadthRatio, String label) {
		if (g2 == null)
			return;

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

	/**
	 * Rotates the point {@code (px, py)} around the center {@code (cx, cy)} by
	 * {@code angleDegrees}, preserving the distance between the two points.
	 */
	private static double[] rotateAroundPoint(double px, double py, double cx, double cy, double angleDegrees) {
		double radius = Math.hypot(px - cx, py - cy);
		double angle = Math.toRadians(angleDegrees) + Math.atan2(py - cy, px - cx);
		return new double[] { cx + radius * Math.cos(angle), cy + radius * Math.sin(angle) };
	}

}
