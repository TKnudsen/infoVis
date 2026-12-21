package com.github.TKnudsen.infoVis.view.painters.treemap;

import static org.junit.Assert.assertEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

/**
 * Checks rendered contour opacity, zoom dependence and independent emphasis.
 *
 * @version 1.03
 * @since 2026
 */
public class TreemapBorderOpacityTest {

	@Test public void contoursFollowInteriorShareInBothLightAndDarkColors() {
		for (Color contour : new Color[] { Color.BLACK, Color.WHITE }) {
			assertPixel(contour, 1, 40, 1, 200);
			// A centered one-pixel border leaves (3-1)*(4-1)/(3*4) = 50% interior.
			assertPixel(contour, 3, 4, 1, contour == Color.BLACK ? 150 : 214);
			assertPixel(contour, 20, 20, 1, contour == Color.BLACK ? 0 : 255);
		}
	}

	@Test public void zoomRestoresContoursAndThinCellsFadeDespiteTheirArea() {
		assertPixel(Color.BLACK, 3, 4, 1, 150);
		assertPixel(Color.BLACK, 3, 4, 2, 76);
		assertPixel(Color.BLACK, 3, 4, 10, 0);
		assertPixel(Color.BLACK, 1, 100, 1, 200);
		assertPixel(Color.BLACK, 10, 10, 1, 42);
	}

	@Test public void baseColorTransparencyAndInteractionEmphasisArePreserved() {
		assertPixel(new Color(0, 0, 0, 128), 3, 4, 1, 175);
		TreemapNode<Integer> leaf = new TreemapNode<>(1, "leaf");
		TreemapPainter<Integer> painter = painter(leaf, 3, 4, 1, Color.BLACK);
		painter.setSelectedFunction(node -> true);
		painter.setHighlightColor(Color.RED);
		painter.setHighlightedFunction(node -> true);
		painter.setHoverColor(Color.WHITE);
		BufferedImage image = render(painter);
		assertEquals(Color.WHITE.getRGB(), image.getRGB(21, 21));
		painter.setHighlightedFunction(node -> false);
		image = render(painter);
		assertEquals(Color.RED.getRGB(), image.getRGB(21, 22));
	}


	@Test public void globalOpacityUsesSummedAreasAndIsIdenticalForDifferentCellSizes() {
		TreemapNode<Integer> root = new TreemapNode<>(null, "root");
		TreemapNode<Integer> large = new TreemapNode<>(1, "large");
		TreemapNode<Integer> thin = new TreemapNode<>(1, "thin");
		root.addChild(large);
		root.addChild(thin);
		TreemapPainter<Integer> painter = new TreemapPainter<>(root);
		painter.setBorderOpacityMode(TreemapPainter.BorderOpacityMode.GLOBAL);
		painter.setLineColor(Color.BLACK);
		painter.setRectangle(new Rectangle2D.Double(0, 0, 500, 500));
		large.setBounds(new Rectangle2D.Double(20, 20, 20, 20));
		thin.setBounds(new Rectangle2D.Double(60, 20, 1, 40));
		painter.setFillColorFunction(node -> new Color(200, 200, 200));
		// 361 interior pixels / 440 total pixels => about 81% contour opacity.
		BufferedImage image = render(painter);
		assertEquals(38, new Color(image.getRGB(20, 30)).getRed(), 1);
		assertEquals(image.getRGB(20, 30), image.getRGB(60, 30));
		painter.setBorderOpacityMode(TreemapPainter.BorderOpacityMode.PER_CELL);
		image = render(painter);
		assertEquals(0, new Color(image.getRGB(20, 30)).getRed());
		assertEquals(200, new Color(image.getRGB(60, 30)).getRed());
		painter.setBorderOpacityMode(TreemapPainter.BorderOpacityMode.GLOBAL);
		painter.setViewTransform(AffineTransform.getScaleInstance(2, 2));
		image = render(painter);
		assertEquals(0, new Color(image.getRGB(40, 60)).getRed());
		assertEquals(image.getRGB(40, 60), image.getRGB(120, 60));
	}

	@Test public void globalRatioExcludesOffscreenCellsAndDoesNotFadeHoverOrSelection() {
		TreemapNode<Integer> root = new TreemapNode<>(null, "root");
		TreemapNode<Integer> visible = new TreemapNode<>(1, "visible");
		TreemapNode<Integer> hidden = new TreemapNode<>(1, "hidden");
		root.addChild(visible);
		root.addChild(hidden);
		TreemapPainter<Integer> painter = new TreemapPainter<>(root);
		painter.setBorderOpacityMode(TreemapPainter.BorderOpacityMode.GLOBAL);
		painter.setLineColor(Color.BLACK);
		painter.setRectangle(new Rectangle2D.Double(0, 0, 50, 100));
		visible.setBounds(new Rectangle2D.Double(20, 20, 3, 4));
		hidden.setBounds(new Rectangle2D.Double(70, 20, 1000, 1000));
		painter.setFillColorFunction(node -> new Color(200, 200, 200));
		assertEquals(150, new Color(render(painter).getRGB(20, 21)).getRed(), 1);
		painter.setSelectedFunction(node -> node == visible);
		painter.setHighlightColor(Color.RED);
		assertEquals(Color.RED.getRGB(), render(painter).getRGB(21, 22));
		painter.setHighlightedFunction(node -> node == visible);
		painter.setHoverColor(Color.WHITE);
		assertEquals(Color.WHITE.getRGB(), render(painter).getRGB(21, 21));
	}

	private static void assertPixel(Color contour, double width, double height, double scale, int gray) {
		TreemapPainter<Integer> painter = painter(new TreemapNode<>(1, "leaf"), width, height, scale, contour);
		BufferedImage image = render(painter);
		Color actual = new Color(image.getRGB((int) (20 * scale), (int) (21 * scale)));
		assertEquals(gray, actual.getRed(), 1);
		assertEquals(gray, actual.getGreen(), 1);
		assertEquals(gray, actual.getBlue(), 1);
	}

	private static TreemapPainter<Integer> painter(TreemapNode<Integer> leaf,
			double width, double height, double scale, Color contour) {
		TreemapPainter<Integer> painter = new TreemapPainter<>(leaf);
		painter.setRectangle(new Rectangle2D.Double(0, 0, 500, 500));
		leaf.setBounds(new Rectangle2D.Double(20, 20, width, height));
		painter.setFillColorFunction(node -> new Color(200, 200, 200));
		painter.setLineColor(contour);
		painter.setBorderOpacityMode(TreemapPainter.BorderOpacityMode.PER_CELL);
		painter.setViewTransform(AffineTransform.getScaleInstance(scale, scale));
		return painter;
	}

	private static BufferedImage render(TreemapPainter<Integer> painter) {
		BufferedImage image = new BufferedImage(500, 500, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setColor(new Color(200, 200, 200));
			graphics.fillRect(0, 0, 500, 500);
			painter.draw(graphics);
		} finally { graphics.dispose(); }
		return image;
	}
}
