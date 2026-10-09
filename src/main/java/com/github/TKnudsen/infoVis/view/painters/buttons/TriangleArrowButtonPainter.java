package com.github.TKnudsen.infoVis.view.painters.buttons;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.glyph.TriangularPlasticPainter;

/**
 * Left- or right-pointing arrow glyph on a focus-dependent background,
 * reusing {@link TriangularPlasticPainter}'s beveled triangle (which always
 * points down on its own) rotated a quarter turn either way.
 *
 * @version 1.0
 * @since 2026
 */
public class TriangleArrowButtonPainter extends ButtonPainter {

	public enum Direction {
		LEFT, RIGHT
	}

	private final Direction direction;
	private final TriangularPlasticPainter trianglePainter;

	public TriangleArrowButtonPainter(Color focusedColor, Color notFocusedColor, Color glyphColor,
			Direction direction) {
		super(focusedColor, notFocusedColor);

		this.direction = direction;
		this.trianglePainter = new TriangularPlasticPainter(glyphColor);
	}

	public void setGlyphColor(Color glyphColor) {
		trianglePainter.setBaseColor(glyphColor);
	}

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);
		if (rectangle != null)
			trianglePainter.setRectangle(rectangle);
	}

	@Override
	public void draw(Graphics2D g2) {
		super.draw(g2);

		if (getRectangle() == null)
			return;

		AffineTransform old = g2.getTransform();
		double angle = direction == Direction.LEFT ? -Math.PI / 2 : Math.PI / 2;
		g2.rotate(angle, getRectangle().getCenterX(), getRectangle().getCenterY());
		trianglePainter.draw(g2);
		g2.setTransform(old);
	}
}
