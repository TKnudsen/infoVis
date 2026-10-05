package com.github.TKnudsen.infoVis.view.painters.buttons;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * Filter symbol: a funnel-like triangle on top of a short vertical bar, drawn
 * without an icon file.
 *
 * @version 2.0
 * @since 2018
 */
public class FilterPainter extends ButtonPainter {

	private final Color filterColor;

	public FilterPainter(Color focusedColor, Color notFocusedColor, Color filterColor) {
		super(focusedColor, notFocusedColor);

		this.filterColor = filterColor;
		setBackgroundPaint(null);
		setDrawOutline(false);
	}

	@Override
	public void draw(Graphics2D g2) {
		super.draw(g2);

		Rectangle2D r = getRectangle();
		if (r == null)
			return;

		Stroke s = g2.getStroke();
		Color c = g2.getColor();
		g2.setColor(filterColor);

		double x = r.getX();
		double y = r.getY();
		double w = r.getWidth();
		double h = r.getHeight();

		Path2D.Double triangle = new Path2D.Double();
		triangle.moveTo(x + 0.15 * w, y + 0.25 * h);
		triangle.lineTo(x + 0.85 * w, y + 0.25 * h);
		triangle.lineTo(x + 0.55 * w, y + 0.55 * h);
		triangle.lineTo(x + 0.45 * w, y + 0.55 * h);
		triangle.closePath();
		g2.fill(triangle);

		g2.fill(new Rectangle2D.Double(x + 0.43 * w, y + 0.55 * h, 0.14 * w, 0.3 * h));

		g2.setStroke(s);
		g2.setColor(c);
	}
}
