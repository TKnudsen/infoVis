package com.github.TKnudsen.infoVis.view.panels.treemap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapDepthColors;

/**
 * Checks bounded monotonic grayscale and legend colors/labels at narrow widths.
 *
 * @version 1.0
 * @since 2026
 */
public class TreemapDepthColorsTest {
	@Test public void paletteUsesContrastingMonotonicGrays() {
		var palette = new TreemapDepthColors(10);
		int previous = 0;
		for (int depth = 0; depth <= 10; depth++) {
			Color color = palette.getColor(depth);
			assertEquals(color.getRed(), color.getGreen());
			assertEquals(color.getRed(), color.getBlue());
			assertTrue(color.getRed() >= 40 && color.getRed() <= 232);
			assertTrue(color.getRed() > previous);
			previous = color.getRed();
		}
		assertEquals(palette.getColor(10), palette.getColor(20));
		assertEquals(new Color(136, 136, 136), new TreemapDepthColors(0).getColor(0));
		assertThrows(IllegalArgumentException.class, () -> palette.getColor(-1));
		var deep = new TreemapDepthColors(20);
		assertEquals(16, deep.getMaximumDepth());
		assertEquals("16+", deep.getDepthLabel(16));
		assertEquals(deep.getColor(16), deep.getColor(20));
		assertEquals(40, deep.getColor(0).getRed());
		assertEquals(232, deep.getColor(16).getRed());
	}

	@Test public void legendMatchesPaletteAndIdentifiesNarrowSwatches() throws Exception {
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			var palette = new TreemapDepthColors(2);
			var legend = new TreemapDepthLegend(palette);
			legend.setSize(120, 22);
			var image = new BufferedImage(120, 22, BufferedImage.TYPE_INT_RGB);
			var graphics = image.createGraphics();
			try { legend.paint(graphics); } finally { graphics.dispose(); }
			for (int depth = 0; depth <= 2; depth++)
				assertEquals(palette.getColor(depth).getRGB(), image.getRGB(depth * 40 + 2, 3));
			legend.setSize(9, 22);
			assertTrue(legend.getToolTipText(new MouseEvent(legend, MouseEvent.MOUSE_MOVED, 0, 0, 7, 8, 0, false)).contains("depth 2"));
		});
	}
}
