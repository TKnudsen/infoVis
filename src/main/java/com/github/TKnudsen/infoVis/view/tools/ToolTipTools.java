package com.github.TKnudsen.infoVis.view.tools;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.model.tools.MathFunctions;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;

/**
 * <p>
 * Utilities for the creation of tool tips
 * </p>
 *
 * @version 1.06
 * @since 2016
 */
public class ToolTipTools {
	public static Rectangle2D createToolTipRectangle(Rectangle2D context, Point p, double width, double height) {
		if (context == null || p == null)
			return null;

		// Prefer placing the box to the left of the pointer (keeps the pointer clear and
		// reads well near the right edge). If that would overflow the left edge, flip it
		// to the right of the pointer. Then clamp fully inside the context so the box is
		// never cut off at either edge; the same left-first/flip logic applies vertically.
		width = Math.max(0, Math.min(width, context.getWidth()));
		height = Math.max(0, Math.min(height, context.getHeight()));
		double xStart = p.getX() - width;
		if (xStart < context.getMinX())
			xStart = p.getX();
		xStart = clamp(xStart, context.getMinX(), context.getMaxX() - width);

		double yStart = p.getY() - height;
		if (yStart < context.getMinY())
			yStart = p.getY();
		yStart = clamp(yStart, context.getMinY(), context.getMaxY() - height);

		return new Rectangle2D.Double(xStart, yStart, width, height);
	}

	/** Clamps {@code value} to [min, max]; returns min when the range is empty (box wider than context). */
	private static double clamp(double value, double min, double max) {
		if (max < min)
			return min;
		return Math.max(min, Math.min(max, value));
	}


	/**
	 * Creates a readable tooltip centered horizontally around the pointer and
	 * constrained to the supplied screen-space viewport. Long text wraps at
	 * measured line boundaries, including within an unbroken word when needed.
	 * The box prefers the space above the pointer, then below it. Text exceeding
	 * the available height ends with an ellipsis; the font is never shrunk.
	 *
	 * @param context screen-space viewport (not zoomed layout bounds)
	 * @param point cursor location in the same coordinates
	 * @param text tooltip content
	 * @param font font used for measurement and drawing
	 * @return tooltip painter, or null when the viewport cannot fit a text line
	 */
	public static StringPainter createWrappedToolTip(Rectangle2D context, Point point, String text, Font font) {
		if (context == null || point == null || font == null || context.isEmpty()) return null;
		final int margin = 6;
		final int padding = 6;
		double availableWidth = Math.min(480, context.getWidth() - 2 * margin);
		double availableHeight = context.getHeight() - 2 * margin;
		if (availableWidth <= 2 * padding) return null;

		Graphics2D measurement = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try {
			FontMetrics metrics = measurement.getFontMetrics(font);
			int maxLines = (int) ((availableHeight - 2 * padding) / metrics.getHeight());
			if (maxLines < 1) return null;
			List<String> lines = new ArrayList<>();
			String content = text == null ? "" : text.replace("\t", "    ").replace("\r\n", "\n").replace('\r', '\n');
			boolean omitted = false;
			for (String paragraph : content.split("\n", -1)) {
				if (lines.size() == maxLines) { omitted = true; break; }
				if (paragraph.isEmpty()) { lines.add(""); continue; }
				AttributedString attributed = new AttributedString(paragraph);
				attributed.addAttribute(TextAttribute.FONT, font);
				LineBreakMeasurer measurer = new LineBreakMeasurer(attributed.getIterator(), metrics.getFontRenderContext());
				while (measurer.getPosition() < paragraph.length()) {
					if (lines.size() == maxLines) { omitted = true; break; }
					int start = measurer.getPosition();
					measurer.nextLayout((float) (availableWidth - 2 * padding));
					int end = measurer.getPosition();
					// Integer font metrics can be slightly wider than text-layout advances.
					while (end > start + 1 && metrics.stringWidth(paragraph.substring(start, end)) > availableWidth - 2 * padding)
						end = paragraph.offsetByCodePoints(end, -1);
					measurer.setPosition(end);
					lines.add(paragraph.substring(start, end));
				}
				if (omitted) break;
			}
			if (omitted) {
				String last = lines.get(lines.size() - 1).stripTrailing();
				while (!last.isEmpty() && metrics.stringWidth(last + "...") > availableWidth - 2 * padding)
					last = last.substring(0, last.offsetByCodePoints(last.length(), -1));
				lines.set(lines.size() - 1, last + "...");
			}
			double width = Math.min(availableWidth, lines.stream().mapToInt(metrics::stringWidth).max().orElse(0) + 2 * padding);
			double height = lines.size() * metrics.getHeight() + 2 * padding;
			double minX = context.getMinX() + margin;
			double minY = context.getMinY() + margin;
			double x = Math.max(minX, Math.min(point.x - width / 2, context.getMaxX() - margin - width));
			double y = point.y - 10 - height;
			if (y < minY) y = point.y + 10;
			y = Math.max(minY, Math.min(y, context.getMaxY() - margin - height));
			StringPainter painter = new StringPainter(String.join("\n", lines));
			painter.setFont(font);
			painter.setOffset(padding);
			painter.setHorizontalStringAlignment(StringPainter.HorizontalStringAlignment.LEFT);
			painter.setRectangle(new Rectangle2D.Double(x, y, width, height));
			painter.setBackgroundPaint(ColorTools.setAlpha(Color.DARK_GRAY, 0.90f));
			painter.setFontColor(Color.WHITE);
			return painter;
		} finally { measurement.dispose(); }
	}

	/**
	 * creates a tool-tip for a numerical value defined by its screen coordinate and
	 * its world value. (inverse).
	 * 
	 * @param p              point
	 * @param screenValue    screen value
	 * @param inverseMapping inverse mapping
	 * @param chartRectangle chart rectangle
	 * @return chart painter
	 */
	public static ChartPainter getTooltipForPositionMapping1D(Point p, Double screenValue, Number inverseMapping,
			Rectangle2D chartRectangle) {
		if (chartRectangle == null)
			return null;

		if (Double.isNaN(screenValue))
			return null;

//		StringPainter stringPainter = new StringPainter("V: " + MathFunctions.round(inverseMapping.doubleValue(), 2)
//				+ ", Pix: " + MathFunctions.round(screenValue, 2));
		StringPainter stringPainter = new StringPainter(
				String.format("%.2f", MathFunctions.round(inverseMapping.doubleValue(), 2)));

		Rectangle2D rect = ToolTipTools.createToolTipRectangle(chartRectangle, p, 140, 32);
		stringPainter.setRectangle(rect);

		stringPainter.setBackgroundPaint(ColorTools.setAlpha(Color.DARK_GRAY, 0.5f));
		stringPainter.setFontColor(Color.WHITE);
		stringPainter.setFontSize(15);

		return stringPainter;
	}
}
