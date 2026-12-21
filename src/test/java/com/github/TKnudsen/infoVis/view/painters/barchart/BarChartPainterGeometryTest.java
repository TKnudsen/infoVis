package com.github.TKnudsen.infoVis.view.painters.barchart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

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
 * @version 1.01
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
		Rectangle2D valid = painter.barPainters.get(1).getBarRectangle();
		assertEquals(List.of(1), painter.getElementsAtPoint(new java.awt.Point((int) valid.getCenterX(), (int) valid.getCenterY())));
		assertEquals(List.of(1), painter.getElementsInRectangle(new Rectangle2D.Double(0, 0, 100, 100)));
		assertTrue(nonTransparentPixels(render(painter)) > 0);
	}

	@Test public void hoverToleratesMissingBarBoundsInsideAnExistingChart() throws Exception {
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			BarChartPainter painter = new BarChartVerticalPainter(List.of(2, 4), List.of(Color.BLUE, Color.BLUE));
			painter.setRectangle(new Rectangle2D.Double(10, 10, 80, 80));
			for (var bar : painter.barPainters) bar.setBarRectangle(null);
			assertNotNull(painter.getRectangle());
			var model = de.javagl.selection.SelectionModels.<Integer>create();
			model.setSelection(List.of(0));
			var handler = new com.github.TKnudsen.infoVis.view.interaction.handlers.HighlightHandler<Integer>(model);
			handler.setHoverSelection(painter);
			var panel = new javax.swing.JPanel(); handler.attachTo(panel);
			panel.dispatchEvent(new java.awt.event.MouseEvent(panel, java.awt.event.MouseEvent.MOUSE_MOVED,
					0, 0, 40, 40, 0, false));
			assertTrue(model.getSelection().isEmpty());
			painter.setRectangle(new Rectangle2D.Double(10, 10, 80, 80));
			Rectangle2D valid = painter.barPainters.get(1).getBarRectangle();
			panel.dispatchEvent(new java.awt.event.MouseEvent(panel, java.awt.event.MouseEvent.MOUSE_MOVED,
					0, 0, (int) valid.getCenterX(), (int) valid.getCenterY(), 0, false));
			assertEquals(java.util.Set.of(1), model.getSelection());
			handler.attachTo(null);
		});
	}

	private static void checkLifecycle(BarChartPainter painter) {
		painter.setSelectedFunction(index -> true);
		painter.setSelectionPaint(Color.RED);
		assertEquals(0, nonTransparentPixels(render(painter)));
		assertTrue(painter.getElementsAtPoint(new java.awt.Point(40, 40)).isEmpty());
		assertTrue(painter.getElementsInRectangle(new Rectangle2D.Double(0, 0, 100, 100)).isEmpty());
		painter.setRectangle(new Rectangle2D.Double(10, 10, 80, 80));
		assertTrue("Selection outline is drawn after layout", redPixels(render(painter)) > 0);
		painter.setRectangle(null);
		assertEquals("Cleared parent bounds must not paint stale children", 0, nonTransparentPixels(render(painter)));
		assertTrue(painter.getElementsInRectangle(new Rectangle2D.Double(0, 0, 100, 100)).isEmpty());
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
