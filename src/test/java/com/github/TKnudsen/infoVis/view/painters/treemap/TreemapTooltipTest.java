package com.github.TKnudsen.infoVis.view.painters.treemap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;

/**
 * Verifies screen-space placement, measured wrapping and bounded rendering.
 *
 * @version 1.0
 * @since 2026
 */
public class TreemapTooltipTest {

	@Test public void centersAroundCursorAndFitsEveryViewportEdgeAfterZoom() {
		Rectangle2D viewport = new Rectangle2D.Double(30, 40, 600, 300);
		TreemapPainter<Integer> painter = painter("A short file name.pdf", viewport);
		StringPainter tooltip = (StringPainter) painter.getTooltip(new Point(330, 220));
		assertEquals(330, tooltip.getRectangle().getCenterX(), 0.001);
		assertTrue(tooltip.getRectangle().getMaxY() < 220);
		AffineTransform zoom = AffineTransform.getTranslateInstance(viewport.getX(), viewport.getY());
		zoom.scale(4, 4);
		zoom.translate(-viewport.getX(), -viewport.getY());
		painter.setViewTransform(zoom);
		for (Point cursor : new Point[] { new Point(31, 41), new Point(629, 41),
				new Point(31, 339), new Point(629, 339) }) {
			tooltip = (StringPainter) painter.getTooltip(cursor);
			assertNotNull(tooltip);
			assertTrue(viewport.contains(tooltip.getRectangle()));
			assertRenderedWithin(tooltip, viewport);
		}
		tooltip = (StringPainter) painter.getTooltip(new Point(330, 41));
		assertTrue(tooltip.getRectangle().getMinY() > 41);
	}

	@Test public void wrapsFullLongPathsAndUnbrokenNamesWithoutShrinkingFont() {
		String path = "D:/folder with spaces/".repeat(15) + "document.pdf";
		Rectangle2D viewport = new Rectangle2D.Double(20, 20, 300, 500);
		StringPainter tooltip = (StringPainter) painter(path, viewport).getTooltip(new Point(170, 270));
		assertTrue(tooltip.getData().contains("\n"));
		assertEquals(path, tooltip.getData().replace("\n", ""));
		assertEquals(13, tooltip.getFontSize());
		assertLinesFit(tooltip);
		assertRenderedWithin(tooltip, viewport);
		String unbroken = "abcdefghijklmnop".repeat(20);
		tooltip = (StringPainter) painter(unbroken, viewport).getTooltip(new Point(170, 270));
		assertTrue(tooltip.getData().contains("\n"));
		assertEquals(unbroken, tooltip.getData().replace("\n", ""));
		assertLinesFit(tooltip);
	}

	@Test public void limitedHeightUsesEllipsisAndTinyViewsDoNotOverflow() {
		Rectangle2D viewport = new Rectangle2D.Double(20, 20, 100, 70);
		StringPainter tooltip = (StringPainter) painter("a long path/".repeat(100), viewport)
				.getTooltip(new Point(70, 55));
		assertTrue(tooltip.getData().endsWith("..."));
		assertTrue(viewport.contains(tooltip.getRectangle()));
		assertLinesFit(tooltip);
		assertRenderedWithin(tooltip, viewport);
		viewport = new Rectangle2D.Double(20, 20, 10, 10);
		assertNull(painter("file", viewport).getTooltip(new Point(25, 25)));
	}

	private static TreemapPainter<Integer> painter(String label, Rectangle2D viewport) {
		TreemapNode<Integer> root = new TreemapNode<>(1, label);
		root.setValue(1);
		TreemapPainter<Integer> painter = new TreemapPainter<>(root);
		painter.setRectangle(viewport);
		return painter;
	}

	private static void assertLinesFit(StringPainter tooltip) {
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try {
			FontMetrics metrics = graphics.getFontMetrics(tooltip.getFont());
			for (String line : tooltip.getData().split("\n", -1))
				assertTrue(metrics.stringWidth(line) <= tooltip.getRectangle().getWidth() - 2 * tooltip.getOffset());
		} finally { graphics.dispose(); }
	}

	private static void assertRenderedWithin(StringPainter tooltip, Rectangle2D viewport) {
		BufferedImage image = new BufferedImage(700, 600, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try { tooltip.draw(graphics); } finally { graphics.dispose(); }
		boolean hasPixels = false;
		for (int y = 0; y < image.getHeight(); y++)
			for (int x = 0; x < image.getWidth(); x++)
				if (new Color(image.getRGB(x, y), true).getAlpha() != 0) {
					hasPixels = true;
					assertTrue("Tooltip pixel outside viewport", viewport.contains(x, y));
				}
		assertTrue(hasPixels);
	}
}
