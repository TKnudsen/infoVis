package com.github.TKnudsen.infoVis.view.panels.treemap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.interaction.AggregatePointSelection;
import com.github.TKnudsen.infoVis.view.interaction.handlers.HighlightHandler;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapMetric;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapNode;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapPainter;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapValues;

import de.javagl.selection.SelectionModels;

/**
 * Verifies aggregate hover caching, shared-model invalidation, exit cleanup and
 * independent treemap outline rendering without changing fill or selection.
 *
 * @version 1.0
 * @since 2026
 */
public class AggregateHighlightTest {
	@Test public void aggregateMembershipIsDeduplicatedAndCached() {
		AtomicInteger calls = new AtomicInteger();
		var adapter = new AggregatePointSelection<Integer, String>(point -> point.x < 0 ? List.of() : List.of(1, 2),
				key -> { calls.incrementAndGet(); return key == 1 ? List.of("a", "b") : List.of("b", "c"); });
		List<String> entities = adapter.getElementsAtPoint(new Point(1, 1));
		assertEquals(List.of("a", "b", "c"), entities);
		assertSame(entities, adapter.getElementsAtPoint(new Point(2, 1)));
		assertEquals(2, calls.get());
		adapter.invalidate(); adapter.getElementsAtPoint(new Point(2, 1));
		assertEquals(4, calls.get());
		assertTrue(adapter.getElementsAtPoint(new Point(-1, 1)).isEmpty());
	}

	@Test public void handlerUpdatesOnlyOnGroupChangeAndRecoversAfterSharedClear() throws Exception {
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			var model = SelectionModels.<String>create();
			AtomicInteger events = new AtomicInteger();
			model.addSelectionListener(event -> events.incrementAndGet());
			var adapter = new AggregatePointSelection<Integer, String>(point -> List.of(0), key -> List.of("a", "b"));
			var panel = new javax.swing.JPanel();
			var handler = new HighlightHandler<String>(model);
			handler.setHoverSelection(adapter); handler.attachTo(panel);
			move(panel); move(panel);
			assertEquals(1, events.get());
			model.clear(); move(panel);
			assertEquals(java.util.Set.of("a", "b"), model.getSelection());
			panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_EXITED, 0, 0, 0, 0, 0, false));
			assertTrue(model.getSelection().isEmpty());
			handler.attachTo(null); move(panel);
			assertTrue(model.getSelection().isEmpty());
		});
	}

	@Test public void hoverOutlinePreservesTileFillAndPersistentSelection() {
		var root = new TreemapNode<String>(null, "root");
		var first = new TreemapNode<String>("a", "a");
		root.addChild(first); root.addChild(new TreemapNode<>("b", "b"));
		TreemapValues.computeValues(root, new TreemapMetric<String>() {
			public double value(String item) { return 1; }
			public double aggregate(List<Double> values) { return values.stream().mapToDouble(Double::doubleValue).sum(); }
		});
		var painter = new TreemapPainter<>(root);
		painter.setRectangle(new Rectangle2D.Double(0, 0, 100, 60));
		painter.setFillColorFunction(node -> Color.RED);
		painter.setHoverColor(Color.WHITE);
		BufferedImage normal = render(painter);
		painter.setHighlightedFunction(node -> node == first);
		BufferedImage hovered = render(painter);
		assertEquals(Color.RED.getRGB(), hovered.getRGB((int) first.getBounds().getCenterX(), (int) first.getBounds().getCenterY()));
		assertTrue(whitePixels(hovered) > whitePixels(normal));
		painter.setSelectedFunction(node -> node == first);
		painter.setHighlightColor(Color.BLUE);
		assertEquals(Color.BLUE.getRGB(), render(painter).getRGB((int) first.getBounds().getCenterX(), (int) first.getBounds().getCenterY()));
	}

	private static void move(javax.swing.JPanel panel) {
		panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_MOVED, 0, 0, 5, 5, 0, false));
	}
	private static BufferedImage render(TreemapPainter<?> painter) {
		BufferedImage image = new BufferedImage(100, 60, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try { painter.draw(graphics); } finally { graphics.dispose(); }
		return image;
	}
	private static int whitePixels(BufferedImage image) {
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
			if (image.getRGB(x, y) == Color.WHITE.getRGB()) count++;
		return count;
	}
}
