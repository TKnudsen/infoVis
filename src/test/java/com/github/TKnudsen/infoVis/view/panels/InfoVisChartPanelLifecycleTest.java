package com.github.TKnudsen.infoVis.view.panels;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.awt.image.BufferedImage;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.panels.distribution1D.Distribution1DVerticalPanel;

/**
 * <p>
 * Checks chart initialization when painting precedes the queued resize event.
 * </p>
 *
 * @version 1.0
 * @since 2026-11-21
 */
public class InfoVisChartPanelLifecycleTest {

	@Test
	public void firstPaintInitializesDistributionAndAxisBeforeResizeEvent() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var panel = new Distribution1DVerticalPanel<Double>(List.of(1d, 2d, 3d), value -> value);
			panel.setSize(200, 200);
			var parent = new JPanel();
			parent.add(panel);
			parent.addNotify();
			try {
				assertNull(panel.getDistribution1DPainter().getChartRectangle());
				paint(panel);
				var bounds = panel.getDistribution1DPainter().getChartRectangle();
				assertNotNull(bounds);
				assertSame(panel.getChartRectangleLayout().getChartRectangle(), bounds);
				paint(panel);
				assertSame(bounds, panel.getDistribution1DPainter().getChartRectangle());
			} finally {
				parent.removeNotify();
			}
		});
	}

	@Test
	public void paintWithoutUsableBoundsDefersUntilPanelIsReady() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var panel = new Distribution1DVerticalPanel<Double>(List.of(1d, 2d, 3d), value -> value);
			var parent = new JPanel();
			parent.add(panel);
			parent.addNotify();
			try {
				paint(panel);
				assertNull(panel.getDistribution1DPainter().getChartRectangle());
				panel.setSize(200, 200);
				paint(panel);
				assertNotNull(panel.getDistribution1DPainter().getChartRectangle());
			} finally {
				parent.removeNotify();
			}
		});
	}

	private static void paint(InfoVisChartPanel panel) {
		var image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
		var graphics = image.createGraphics();
		try {
			panel.paintComponent(graphics);
		} finally {
			graphics.dispose();
		}
	}
}
