package com.github.TKnudsen.infoVis.view.panels.treemap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapMetric;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapNode;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapValues;

/**
 * <p>
 * Checks cursor anchoring, transformed picking/tooltips, gesture separation,
 * hierarchy resets and stable outline width using real Swing mouse events.
 * </p>
 *
 * @version 1.02
 * @since 2026
 */
public class TreemapZoomTest {

	@Test public void zoomKeepsTheAnchorAndOriginalTileBounds() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var leaf = panel.getDisplayRoot().getChildren().get(0);
			Rectangle2D original = (Rectangle2D) leaf.getBounds().clone();
			Point anchor = center(original);
			panel.zoomAt(2, anchor);
			Point2D mapped = panel.getTreemapPainter().getViewTransform().transform(anchor, null);
			assertEquals(anchor.x, mapped.getX(), 1e-9);
			assertEquals(anchor.y, mapped.getY(), 1e-9);
			assertEquals(original, leaf.getBounds());
			assertEquals(List.of(leaf), panel.getTreemapPainter().getElementsAtPoint(anchor));
			assertEquals(List.of(leaf), panel.getTreemapPainter().getElementsInRectangle(
					new Rectangle2D.Double(anchor.x - 2, anchor.y - 2, 4, 4)));
			StringPainter tooltip = (StringPainter) panel.getTreemapPainter().getTooltip(anchor);
			assertEquals(leaf.getLabel(), tooltip.getData());
			assertTrue(tooltip.getRectangle().getWidth() < 200);
		});
	}

	@Test public void wheelAndMiddleDragDoNotChangeSelection() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var leaf = panel.getDisplayRoot().getChildren().get(0);
			panel.getSelectionModel().setSelection(List.of(leaf));
			panel.dispatchEvent(new MouseWheelEvent(panel, MouseEvent.MOUSE_WHEEL, 0, 0, 100, 80,
					0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
			assertTrue(panel.getZoomFactor() > 1);
			panel.zoomAt(2, new Point(100, 80));
			double oldPan = panel.getTreemapPainter().getViewTransform().getTranslateX();
			mouse(panel, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON2_DOWN_MASK, 90, 80, MouseEvent.BUTTON2);
			mouse(panel, MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON2_DOWN_MASK, 110, 90, MouseEvent.NOBUTTON);
			mouse(panel, MouseEvent.MOUSE_RELEASED, 0, 110, 90, MouseEvent.BUTTON2);
			assertEquals(oldPan + 20, panel.getTreemapPainter().getViewTransform().getTranslateX(), 1e-9);
			assertEquals(java.util.Set.of(leaf), panel.getSelectionModel().getSelection());
		});
	}

	@Test public void rightDragPansWithoutChangingSelectionAndStopsOnRelease() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var leaf = panel.getDisplayRoot().getChildren().get(0);
			panel.getSelectionModel().setSelection(List.of(leaf));
			panel.zoomAt(2, new Point(100, 80));
			AffineTransform before = panel.getTreemapPainter().getViewTransform();
			mouse(panel, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3_DOWN_MASK, 90, 80, MouseEvent.BUTTON3);
			mouse(panel, MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON3_DOWN_MASK, 110, 90, MouseEvent.NOBUTTON);
			mouse(panel, MouseEvent.MOUSE_RELEASED, 0, 110, 90, MouseEvent.BUTTON3);
			AffineTransform after = panel.getTreemapPainter().getViewTransform();
			assertEquals(before.getTranslateX() + 20, after.getTranslateX(), 1e-9);
			assertEquals(before.getTranslateY() + 10, after.getTranslateY(), 1e-9);
			mouse(panel, MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON3_DOWN_MASK, 130, 100, MouseEvent.NOBUTTON);
			assertEquals(after, panel.getTreemapPainter().getViewTransform());
			assertEquals(java.util.Set.of(leaf), panel.getSelectionModel().getSelection());
		});
	}

	@Test public void leftClickAndRectangleSelectionUseZoomedCoordinates() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var leaf = panel.getDisplayRoot().getChildren().get(0);
			Point anchor = center(leaf.getBounds());
			panel.zoomAt(2, anchor);
			mouse(panel, MouseEvent.MOUSE_CLICKED, 0, anchor.x, anchor.y, MouseEvent.BUTTON1);
			assertEquals(java.util.Set.of(leaf), panel.getSelectionModel().getSelection());
			panel.getSelectionModel().clear();
			mouse(panel, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1_DOWN_MASK, anchor.x - 3, anchor.y - 3, MouseEvent.BUTTON1);
			mouse(panel, MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON1_DOWN_MASK, anchor.x + 3, anchor.y + 3, MouseEvent.NOBUTTON);
			mouse(panel, MouseEvent.MOUSE_RELEASED, 0, anchor.x + 3, anchor.y + 3, MouseEvent.BUTTON1);
			assertEquals(java.util.Set.of(leaf), panel.getSelectionModel().getSelection());
		});
	}

	@Test public void scopeChangesResetZoomButReselectingCurrentScopeDoesNot() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var root = panel.getDisplayRoot();
			panel.zoomAt(4, new Point(100, 80));
			panel.showNode(root);
			assertEquals(4, panel.getZoomFactor(), 0);
			panel.showNode(root.getChildren().get(0));
			assertEquals(1, panel.getZoomFactor(), 0);
			panel.goUp();
			assertSame(root, panel.getDisplayRoot());
			panel.zoomAt(2, new Point(100, 80));
			panel.resetZoom();
			assertTrue(panel.getTreemapPainter().getViewTransform().isIdentity());
		});
	}

	@Test public void outlinesStayThinAndGraphicsStateIsRestored() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			panel.setFillColorFunction(node -> Color.WHITE);
			panel.setLineColor(Color.BLACK);
			int normal = interiorDarkPixels(render(panel));
			panel.zoomAt(8, new Point(100, 80));
			int zoomed = interiorDarkPixels(render(panel));
			assertTrue(normal > 0);
			assertTrue("Outlines must not become eight times thicker", zoomed <= normal + 2);
		});
	}

	@Test public void zoomIsOptInAndTransformsAreDefensive() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			panel.setZoomEnabled(false);
			panel.zoomAt(2, new Point(100, 80));
			assertEquals(1, panel.getZoomFactor(), 0);
			assertThrows(IllegalArgumentException.class, () -> panel.zoomAt(Double.NaN, new Point(100, 80)));
			assertThrows(IllegalArgumentException.class, () -> panel.getTreemapPainter().setViewTransform(
					AffineTransform.getRotateInstance(0.5)));
			AffineTransform copy = panel.getTreemapPainter().getViewTransform();
			copy.translate(10, 20);
			assertTrue(panel.getTreemapPainter().getViewTransform().isIdentity());
		});
	}


	@Test public void wheelAtMinimumRevealsParentContextWithoutChangingSelection() throws Exception {
		onEdt(() -> {
			TreemapNode<Integer> root = new TreemapNode<>(null, "root");
			for (int i = 0; i < 4; i++) {
				TreemapNode<Integer> folder = new TreemapNode<>(null, "folder-" + i);
				root.addChild(folder);
				for (int j = 0; j < 4; j++) folder.addChild(new TreemapNode<>(1, "file-" + j));
			}
			TreemapValues.computeValues(root, new TreemapMetric<Integer>() {
				public double value(Integer item) { return item; }
				public double aggregate(List<Double> values) { return values.stream().mapToDouble(Double::doubleValue).sum(); }
			});
			TreemapPanel<Integer> panel = new TreemapPanel<>(root);
			panel.setSize(200, 160);
			panel.getTreemapPainter().setRectangle(new Rectangle2D.Double(0, 0, 200, 160));
			panel.setZoomEnabled(true);
			TreemapNode<Integer> folder = root.getChildren().get(0);
			panel.showNode(folder);
			TreemapNode<Integer> selected = folder.getChildren().get(0);
			panel.getSelectionModel().setSelection(List.of(selected));
			int[] changes = { 0 };
			panel.setOnDisplayRootChanged(node -> changes[0]++);
			panel.zoomAt(1.01, new Point(100, 80));
			wheel(panel, 1, 100, 80);
			assertSame(folder, panel.getDisplayRoot());
			assertEquals(1, panel.getZoomFactor(), 0);
			wheel(panel, 1, 100, 80);
			assertSame(root, panel.getDisplayRoot());
			assertEquals(1, changes[0]);
			assertEquals(java.util.Set.of(selected), panel.getSelectionModel().getSelection());
			Rectangle2D formerScope = panel.getTreemapPainter().getViewTransform()
					.createTransformedShape(folder.getBounds()).getBounds2D();
			assertTrue(formerScope.getWidth() < 200);
			assertTrue(formerScope.getHeight() < 160);
			assertEquals(100, formerScope.getCenterX(), 20);
			assertEquals(80, formerScope.getCenterY(), 20);
			wheel(panel, 100, 100, 80);
			assertSame(root, panel.getDisplayRoot());
			assertEquals(1, panel.getZoomFactor(), 0);
			wheel(panel, 1, 100, 80);
			assertSame(root, panel.getDisplayRoot());
			assertEquals(1, changes[0]);
		});
	}

	@Test public void wheelParentNavigationRespectsDisabledZoomAndViewportBounds() throws Exception {
		onEdt(() -> {
			var panel = fixture();
			var leaf = panel.getDisplayRoot().getChildren().get(0);
			panel.showNode(leaf);
			wheel(panel, 1, 250, 200);
			assertSame(leaf, panel.getDisplayRoot());
			panel.setZoomEnabled(false);
			wheel(panel, 1, 100, 80);
			assertSame(leaf, panel.getDisplayRoot());
		});
	}

	private static void wheel(TreemapPanel<?> panel, int rotation, int x, int y) {
		panel.dispatchEvent(new MouseWheelEvent(panel, MouseEvent.MOUSE_WHEEL, 0, 0, x, y,
				0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
	}

	private static TreemapPanel<Integer> fixture() {
		TreemapNode<Integer> root = new TreemapNode<>(null, "root");
		for (int i = 0; i < 4; i++) root.addChild(new TreemapNode<>(1, "leaf-" + i));
		TreemapValues.computeValues(root, new TreemapMetric<Integer>() {
			public double value(Integer item) { return item; }
			public double aggregate(List<Double> values) { return values.stream().mapToDouble(Double::doubleValue).sum(); }
		});
		TreemapPanel<Integer> panel = new TreemapPanel<>(root);
		panel.setSize(200, 160);
		panel.getTreemapPainter().setRectangle(new Rectangle2D.Double(0, 0, 200, 160));
		panel.setZoomEnabled(true);
		return panel;
	}

	private static Point center(Rectangle2D bounds) { return new Point((int) bounds.getCenterX(), (int) bounds.getCenterY()); }
	private static void mouse(TreemapPanel<?> panel, int type, int modifiers, int x, int y, int button) {
		panel.dispatchEvent(new MouseEvent(panel, type, 0, modifiers, x, y, 1, false, button));
	}
	private static BufferedImage render(TreemapPanel<?> panel) {
		BufferedImage image = new BufferedImage(200, 160, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		AffineTransform transform = graphics.getTransform();
		java.awt.Stroke stroke = graphics.getStroke();
		try {
			panel.getTreemapPainter().draw(graphics);
			assertEquals(transform, graphics.getTransform());
			assertSame(stroke, graphics.getStroke());
		} finally { graphics.dispose(); }
		return image;
	}
	private static int interiorDarkPixels(BufferedImage image) {
		int count = 0;
		for (int x = 20; x < 180; x++) if ((image.getRGB(x, 40) & 0xffffff) < 0xaaaaaa) count++;
		return count;
	}
	private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
}
