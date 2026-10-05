package com.github.TKnudsen.infoVis.view.painters.glyph.primitives;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;

/**
 * Draws a filled and/or outlined circle inscribed in the painter's
 * rectangle, centered on it and sized to the shorter of its two sides.
 *
 * @version 1.02
 * @since 2016
 */
public class CirclePainter extends ChartPainter {

	private Rectangle2D.Double square = new Rectangle2D.Double();
	private Arc2D.Double arc = new Arc2D.Double();

	protected boolean fill = true;

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);

		if (rectangle == null)
			return;

		double width = rectangle.getWidth();
		double height = rectangle.getHeight();
		double x = rectangle.getX();
		double y = rectangle.getY();

		double edgeLength = Math.min(width, height) - 2;

		square.setRect(x + (width - edgeLength) * 0.5, y + (height - edgeLength) * 0.5, edgeLength, edgeLength);
		arc.setArc(square, 90, 360, Arc2D.OPEN);
	}

	public void draw(Graphics2D g2) {
		super.draw(g2);

		Color c = g2.getColor();

		if (fill && getRectangle() != null && getPaint() != null) {
			g2.setPaint(getPaint());
			g2.fill(arc);
		}

		if (isDrawOutline() && getRectangle() != null) {
			g2.setPaint(getBorderPaint());
			g2.draw(arc);
		}

		g2.setColor(c);
	}

	public boolean isFill() {
		return fill;
	}

	public void setFill(boolean fill) {
		this.fill = fill;
	}
}
