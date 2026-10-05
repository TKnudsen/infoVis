package com.github.TKnudsen.infoVis.view.painters.buttons;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;

import com.github.TKnudsen.infoVis.view.tools.BasicStrokeTools;

/**
 * Close symbol (X) on a focus-dependent background. The X itself is white by default and can be recolored.
 *
 * @version 1.0
 */
public class CloseButtonPainter extends ButtonPainter {

	private Color glyphColor = Color.WHITE;
	private Color focusedGlyphColor = Color.WHITE;

	public CloseButtonPainter(Color focusedColor, Color notFocusedColor) {
		super(focusedColor, notFocusedColor);
	}

	public void setGlyphColor(Color glyphColor) {
		this.glyphColor = glyphColor;
	}

	public void setFocusedGlyphColor(Color focusedGlyphColor) {
		this.focusedGlyphColor = focusedGlyphColor;
	}

	@Override
	public void draw(Graphics2D g2) {
		super.draw(g2);

		if (getRectangle() == null)
			return;

		Color c = g2.getColor();
		Stroke stroke = g2.getStroke();

		float strokeWidth = (float) (getRectangle().getWidth() * 0.15);

		g2.setColor(isFocused() ? focusedGlyphColor : glyphColor);
		g2.setStroke(BasicStrokeTools.get(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_BEVEL));
		g2.drawLine((int) (getRectangle().getX() + 1.5 * strokeWidth), (int) (getRectangle().getY() + 1.5 * strokeWidth),
				(int) (getRectangle().getX() + getRectangle().getWidth() - 1.5 * strokeWidth),
				(int) (getRectangle().getY() + getRectangle().getHeight() - 1.5 * strokeWidth));
		g2.drawLine((int) (getRectangle().getX() + getRectangle().getWidth() - 1.5 * strokeWidth),
				(int) (getRectangle().getY() + 1.5 * strokeWidth), (int) (getRectangle().getX() + 1.5 * strokeWidth),
				(int) (getRectangle().getY() + getRectangle().getHeight() - 1.5 * strokeWidth));

		if (isDrawOutline()) {
			g2.setPaint(getBorderPaint());
			g2.setStroke(BasicStrokeTools.get(1));
			g2.draw(getRectangle());
		}

		g2.setColor(c);
		g2.setStroke(stroke);
	}
}
