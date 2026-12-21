package com.github.TKnudsen.infoVis.view.painters.barchart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunction;

/**
 * <p>
 * Verifies signed bar geometry and baseline updates in both chart orientations.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class DivergingBarChartTest {

	@Test
	public void barsExtendFromBaselineToTheirValuesForBothOrientations() {
		for (boolean horizontal : new boolean[]{true, false}) {
			for (var values : List.of(List.of(-4, 2, 0), List.of(-4, -2), List.of(2, 4))) {
				BarChartPainter chart = chart(horizontal, values);
				chart.setRectangle(new Rectangle2D.Double(10, 20, 300, 200));
				check(chart, horizontal);
				chart.setBaselineValue(-1);
				check(chart, horizontal);
			}
		}
	}

	@Test
	public void externalMappingSurvivesBaselineAndAnchoringChanges() {
		for (boolean horizontal : new boolean[]{true, false}) {
			BarChartPainter chart = chart(horizontal, List.of(-4, 2));
			var mapping = new PositionEncodingFunction(-10, 10, 0d, 1d, !horizontal);
			chart.setPositionEncodingFunction(mapping);
			chart.setRectangle(new Rectangle2D.Double(10, 20, 300, 200));
			chart.setBaselineValue(1);
			chart.setAnchorBaselineInDomain(false);
			assertSame(mapping, chart.getPositionEncodingFunction());
			assertEquals(-10, mapping.getMinWorldValue().doubleValue(), 0);
			assertEquals(10, mapping.getMaxWorldValue().doubleValue(), 0);
			check(chart, horizontal);
		}
	}

	@Test
	public void constantZeroAndEmptyChartsHaveUsableDomains() {
		for (boolean horizontal : new boolean[]{true, false}) {
			for (var values : List.of(List.<Integer>of(), List.of(0, 0), List.of(-2, -2))) {
				var chart = chart(horizontal, values);
				double min = chart.getPositionEncodingFunction().getMinWorldValue().doubleValue();
				double max = chart.getPositionEncodingFunction().getMaxWorldValue().doubleValue();
				assertTrue(Double.isFinite(min));
				assertTrue(max > min);
			}
		}
	}

	@Test
	public void baselineCanBeShownAndHiddenInBothOrientations() {
		for (boolean horizontal : new boolean[]{true, false}) {
			var chart = chart(horizontal, List.of(-4, 2));
			chart.setGridSpacing(30);
			chart.setDrawBarOutlines(false);
			chart.setBaselinePaint(Color.RED);
			chart.setRectangle(new Rectangle2D.Double(10, 20, 300, 200));
			assertTrue(redPixels(chart) > 0);
			chart.setDrawBaseline(false);
			assertEquals(0, redPixels(chart));
		}
	}

	private static int redPixels(BarChartPainter chart) {
		var image = new java.awt.image.BufferedImage(340, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		var graphics = image.createGraphics();
		try {
			chart.draw(graphics);
		} finally {
			graphics.dispose();
		}
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if (image.getRGB(x, y) == Color.RED.getRGB())
					count++;
			}
		}
		return count;
	}

	private static BarChartPainter chart(boolean horizontal, List<Integer> values) {
		var colors = values.stream().map(v -> Color.BLUE).toList();
		return horizontal ? new BarChartHorizontalPainter(values, colors) : new BarChartVerticalPainter(values, colors);
	}

	private static void check(BarChartPainter chart, boolean horizontal) {
		double baseline = chart.getPositionEncodingFunction().apply(chart.getMinValue());
		var bars = chart.getBarRectangles();
		for (int i = 0; i < bars.size(); i++) {
			double value = chart.getPositionEncodingFunction().apply(chart.getData().get(i));
			Rectangle2D bar = bars.get(i);
			assertEquals(Math.min(baseline, value), horizontal ? bar.getMinX() : bar.getMinY(), 1e-8);
			assertEquals(Math.abs(value - baseline), horizontal ? bar.getWidth() : bar.getHeight(), 1e-8);
		}
	}

}
