package com.github.TKnudsen.infoVis.view.painters.treemap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

/**
 * Checks theme-independent subpixel fills on a neutral viewport backing.
 *
 * @version 1.01
 * @since 2026
 */
public class TreemapBackingTest {

	@Test public void denseCellsRenderIdenticallyAcrossBackgroundsInBothOpacityModesAndAfterZoom() {
		TreemapNode<Integer> root = new TreemapNode<>(null, "root");
		for (int i = 0; i < 64 * 64; i++) root.addChild(new TreemapNode<>(i, "leaf"));
		TreemapPainter<Integer> painter = new TreemapPainter<>(root);
		var panel = new com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanel(painter);
		painter.setRectangle(new Rectangle2D.Double(10, 10, 40, 40));
		for (int i = 0; i < root.getChildren().size(); i++)
			root.getChildren().get(i).setBounds(new Rectangle2D.Double(
					10 + (i % 64) * 0.625, 10 + (i / 64) * 0.625, 0.625, 0.625));
		painter.setFillColorFunction(node -> node.getItem() % 7 == 0 ? Color.YELLOW
				: node.getItem() % 11 == 0 ? Color.RED : new Color(100, 100, 100));

		// Reproduce the theme leak when there is no fixed backing.
		painter.setViewportBackingColor(null);
		BufferedImage dark = render(painter, Color.BLACK);
		BufferedImage bright = render(painter, Color.WHITE);
		assertNotEquals(dark.getRGB(20, 20), bright.getRGB(20, 20));
		painter.setViewportBackingColor(Color.GRAY);
		for (var mode : TreemapPainter.BorderOpacityMode.values()) {
			painter.setBorderOpacityMode(mode);
			for (int zoom : new int[] { 1, 4 }) {
				AffineTransform transform = AffineTransform.getTranslateInstance(10, 10);
				transform.scale(zoom, zoom);
				transform.translate(-10, -10);
				painter.setViewTransform(transform);
				panel.setBackground(Color.BLACK);
				assertNull(painter.getBackgroundPaint());
				dark = render(painter, Color.BLACK);
				panel.setBackground(Color.WHITE);
				assertNull(painter.getBackgroundPaint());
				bright = render(painter, Color.WHITE);
				for (int y = 10; y < 50; y++)
					for (int x = 10; x < 50; x++)
						assertEquals("Theme changed a treemap pixel", dark.getRGB(x, y), bright.getRGB(x, y));
				assertEquals(Color.BLACK.getRGB(), dark.getRGB(5, 5));
				assertEquals(Color.WHITE.getRGB(), bright.getRGB(5, 5));
			}
		}
	}

	private static BufferedImage render(TreemapPainter<Integer> painter, Color background) {
		BufferedImage image = new BufferedImage(60, 60, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setColor(background);
			graphics.fillRect(0, 0, 60, 60);
			painter.draw(graphics);
		} finally { graphics.dispose(); }
		return image;
	}
}
