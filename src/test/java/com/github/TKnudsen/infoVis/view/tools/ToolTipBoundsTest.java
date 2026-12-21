package com.github.TKnudsen.infoVis.view.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.painters.scatterplot.ScatterPlotPainter;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;

/**
 * <p>
 * Verifies bounded tooltip placement and reuse of measured text wrapping.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ToolTipBoundsTest {

	@Test
	public void oversizedBoxesAndOffsetContextsStayInsideTheirViewport() {
		var context = new Rectangle2D.Double(25, 40, 160, 100);
		for (Point p : List.of(new Point(25, 40), new Point(180, 135))) {
			Rectangle2D box = ToolTipTools.createToolTipRectangle(context, p, 900, 500);
			assertTrue(context.contains(box));
			assertEquals(160, box.getWidth(), 0);
		}
	}

	@Test
	public void longScatterplotLabelsWrapInsideTheChartWithoutShrinkingFonts() {
		var plot = new ScatterPlotPainter<Integer>(List.of(0, 1), x -> Color.BLUE, x -> (double) x, x -> (double) x);
		plot.setRectangle(new Rectangle2D.Double(25, 40, 220, 160));
		plot.setToolTipMapping(x -> "A very long apartment description with words ".repeat(12));
		var tip = (StringPainter) plot.getTooltip(new Point(25, 200));
		assertNotNull(tip);
		assertTrue(plot.getChartRectangle().contains(tip.getRectangle()));
		assertTrue(tip.getString().contains("\n"));
		assertEquals(15, tip.getFont().getSize());
		assertTrue(tip.getString().endsWith("..."));
	}

}
