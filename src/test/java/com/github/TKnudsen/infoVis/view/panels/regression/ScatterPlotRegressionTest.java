package com.github.TKnudsen.infoVis.view.panels.regression;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlot;
import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlots;

/**
 * Numerical, mapping-lifecycle and viewport regressions for optional attachments.
 *
 * @version 1.0
 * @since 2026
 */
public class ScatterPlotRegressionTest {

	private final List<double[]> points = List.of(new double[] { 1, 3 }, new double[] { 2, 5 },
			new double[] { 3, 7 }, new double[] { 4, 9 });

	private ScatterPlot<double[]> plot(List<double[]> data) {
		return ScatterPlots.create(data, point -> point[0], point -> point[1], point -> Color.BLUE, true, null);
	}

	@Test
	public void exactPositiveAndNegativeFitsAndRemoval() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var plot = plot(points);
			int initial = plot.getChartPainters().size();
			var attachment = ScatterPlots.addLinearRegression(plot);
			assertEquals(initial + 1, plot.getChartPainters().size());
			assertEquals(2, attachment.getResult().slope(), 1e-12);
			assertEquals(1, attachment.getResult().intercept(), 1e-12);
			assertEquals(1, attachment.getResult().rSquared(), 1e-12);
			plot.setWorldPositionMappings(point -> point[0], point -> -point[1]);
			assertEquals(-2, attachment.getResult().slope(), 1e-12);
			assertEquals(-1, attachment.getResult().intercept(), 1e-12);
			assertEquals(1, attachment.getResult().rSquared(), 1e-12);
			var last = attachment.getResult();
			attachment.close();
			attachment.close();
			assertEquals(initial, plot.getChartPainters().size());
			plot.setWorldPositionMappings(point -> point[0], point -> point[1]);
			assertSame(last, attachment.getResult());
		});
	}

	@Test
	public void originalValuesAreFittedRatherThanClampedDisplayCoordinates() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var plot = ScatterPlots.create(points, point -> point[0], point -> Math.min(5, point[1]),
					point -> Color.BLUE, true, null);
			var fit = ScatterPlots.addLinearRegression(plot, point -> point[0], point -> point[1]);
			assertEquals(2, fit.getResult().slope(), 1e-12);
			assertEquals(1, fit.getResult().rSquared(), 1e-12);
			assertEquals(4, fit.getResult().sampleSize());
		});
	}

	@Test
	public void paintingAndAxisChangesNeverRefitAndClippingPreservesOutsidePixels() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var plot = plot(points);
			AtomicInteger evaluations = new AtomicInteger();
			var fit = ScatterPlots.addLinearRegression(plot, point -> {
				evaluations.incrementAndGet();
				return point[0];
			}, point -> point[1]);
			var result = fit.getResult();
			int initial = evaluations.get();
			plot.setYAxisMinValue(4.0);
			plot.setYAxisMaxValue(6.0);
			plot.getXPositionEncodingFunction().setMinPixel(20.0);
			plot.getXPositionEncodingFunction().setMaxPixel(180.0);
			plot.getYPositionEncodingFunction().setMinPixel(180.0);
			plot.getYPositionEncodingFunction().setMaxPixel(20.0);
			fit.getPainter().setRectangle(new Rectangle2D.Double(20, 20, 160, 160));
			fit.setDrawAnnotation(false);
			BufferedImage image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
			var graphics = image.createGraphics();
			for (int i = 0; i < 100; i++)
				fit.getPainter().draw(graphics);
			graphics.dispose();
			assertEquals(initial, evaluations.get());
			assertSame(result, fit.getResult());
			assertEquals(0, image.getRGB(10, 10));
			int painted = 0;
			for (int y = 20; y < 180; y++)
				for (int x = 20; x < 180; x++)
					if ((image.getRGB(x, y) >>> 24) != 0)
						painted++;
			assertTrue(painted > 10);
			fit.setVisible(false);
			assertFalse(fit.getPainter().isVisible());
		});
	}

	@Test
	public void invalidOriginalObservationsAndDegenerateFitsAreExplicit() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var plot = plot(points);
			var fit = ScatterPlots.addLinearRegression(plot, point -> point[0] == 1 ? Double.NaN : 1.0,
					point -> point[1]);
			assertEquals(3, fit.getResult().sampleSize());
			assertEquals(1, fit.getResult().excludedSamples());
			assertFalse(fit.getResult().isDefined());
			assertTrue(fit.getPainter().getAnnotation().contains("unavailable"));
			fit.close();
			var constant = ScatterPlots.addLinearRegression(plot, point -> point[0], point -> 3.0);
			assertEquals(0, constant.getResult().slope(), 1e-12);
			assertTrue(Double.isNaN(constant.getResult().rSquared()));
		});
	}
	@Test
	public void weakAndEmptyFitsDoNotReportPerfectExplanation() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			var plot = plot(List.of(new double[] { 1, 1 }, new double[] { 2, 0 },
					new double[] { 3, 0 }, new double[] { 4, 1 }));
			var weak = ScatterPlots.addLinearRegression(plot);
			assertEquals(0, weak.getResult().slope(), 1e-12);
			assertEquals(0, weak.getResult().rSquared(), 1e-12);
			weak.close();
			var empty = ScatterPlots.addLinearRegression(plot, point -> (Double) null, point -> point[1]);
			assertEquals(0, empty.getResult().sampleSize());
			assertEquals(4, empty.getResult().excludedSamples());
			assertFalse(empty.getResult().isDefined());
		});
	}

}
