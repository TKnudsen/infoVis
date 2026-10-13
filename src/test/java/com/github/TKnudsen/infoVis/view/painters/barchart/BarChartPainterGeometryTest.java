package com.github.TKnudsen.infoVis.view.painters.barchart;

import static org.junit.Assert.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

/**
 * <p>
 * Selected charts can repaint before layout when a look-and-feel refresh and
 * reaggregation replace their panels. Missing geometry must not be drawn;
 * selection must render normally once bounds arrive.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class BarChartPainterGeometryTest {

	@Test public void selectedVerticalChartToleratesMissingAndRestoredBounds() {
		checkLifecycle(new BarChartVerticalPainter(List.of(2, 4), List.of(Color.BLUE, Color.BLUE)));
	}

	@Test public void selectedHorizontalChartToleratesMissingAndRestoredBounds() {
		checkLifecycle(new BarChartHorizontalPainter(List.of(2, 4), List.of(Color.BLUE, Color.BLUE)));
	}

	@Test public void skipsAnIndividualBarWithoutGeometry() {
		BarChartPainter painter = new BarChartVerticalPainter(List.of(2, 4), List.of(Color.BLUE, Color.BLUE));
		painter.setRectangle(new Rectangle2D.Double(10, 10, 80, 80));
		painter.setSelectedFunction(index -> true);
		painter.setSelectionPaint(Color.RED);
		painter.barPainters.get(0).setBarRectangle(null);
		assertTrue(nonTransparentPixels(render(painter)) > 0);
	}

	private static void checkLifecycle(BarChartPainter painter) {
		painter.setSelectedFunction(index -> true);
		painter.setSelectionPaint(Color.RED);
		assertEquals(0, nonTransparentPixels(render(painter)));
		painter.setRectangle(new Rectangle2D.Double(10, 10, 80, 80));
		assertTrue("Selection outline is drawn after layout", redPixels(render(painter)) > 0);
		painter.setRectangle(null);
		assertEquals("Cleared parent bounds must not paint stale children", 0, nonTransparentPixels(render(painter)));
		painter.setRectangle(new Rectangle2D.Double(15, 15, 70, 70));
		assertTrue(redPixels(render(painter)) > 0);
	}

	private static BufferedImage render(BarChartPainter painter) {
		BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try { painter.draw(graphics); } finally { graphics.dispose(); }
		return image;
	}

	private static int nonTransparentPixels(BufferedImage image) {
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
			if ((image.getRGB(x, y) >>> 24) != 0) count++;
		return count;
	}

	private static int redPixels(BufferedImage image) {
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
			if (image.getRGB(x, y) == Color.RED.getRGB()) count++;
		return count;
	}
}
