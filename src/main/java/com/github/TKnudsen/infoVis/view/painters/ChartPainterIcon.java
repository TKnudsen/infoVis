package com.github.TKnudsen.infoVis.view.painters;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

import javax.swing.Icon;

/**
 * Adapts any {@link ChartPainter} to Swing's {@link Icon}, so it can be used
 * anywhere Swing wants one (a {@code JLabel}, {@code JButton}, menu item,
 * ...) instead of a static image -- e.g. the same vector glyph a caller
 * already draws elsewhere in an {@code InfoVisChartPanel} can be reused as a
 * plain Swing icon, keeping the look consistent across both.
 *
 * @version 1.0
 * @since 2026
 */
public class ChartPainterIcon implements Icon {

	private final ChartPainter painter;
	private final int width;
	private final int height;

	public ChartPainterIcon(ChartPainter painter, int width, int height) {
		this.painter = painter;
		this.width = width;
		this.height = height;
	}

	@Override
	public void paintIcon(Component c, Graphics g, int x, int y) {
		painter.setRectangle(new Rectangle2D.Double(x, y, width, height));
		painter.draw((Graphics2D) g);
	}

	@Override
	public int getIconWidth() {
		return width;
	}

	@Override
	public int getIconHeight() {
		return height;
	}
}
