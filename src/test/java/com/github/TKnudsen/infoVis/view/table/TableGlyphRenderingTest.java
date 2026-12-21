package com.github.TKnudsen.infoVis.view.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;

/**
 * <p>
 * Verifies bipolar magnitude, color, square geometry, resizing and narrow-cell
 * text fallback.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class TableGlyphRenderingTest {

	@Test
	public void bipolarAreaTracksAbsoluteScoreAndKeepsItsSignAfterColumnReordering() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JTable table = new JTable(new Values());
			table.moveColumn(0, 1);
			MyTableCellDefaultRenderer renderer = new MyTableCellDefaultRenderer(true, true, true);
			renderer.setGlyphType(MyTableCellDefaultRenderer.Glyph.Bipolar);
			double full = 0;
			for (int row = 0; row < 5; row++) {
				Component cell = renderer.getTableCellRendererComponent(table, table.getValueAt(row, 1), false, false,
						row, 1);
				render(cell, 100, 30);
				SizeEncodingChartPanel glyph = find(cell, SizeEncodingChartPanel.class);
				if (row == 4) {
					assertNull(glyph);
					assertNotNull(((JComponent) cell).getToolTipText());
					continue;
				}
				assertNotNull(glyph);
				ChartPainter painter = glyph.getChartPainters().iterator().next();
				Rectangle2D r = painter.getRectangle();
				assertEquals(r.getWidth(), r.getHeight(), 1e-9);
				assertEquals(glyph.getWidth() / 2.0, r.getCenterX(), 1.1);
				double area = r.getWidth() * r.getHeight();
				if (row == 0)
					full = area;
				else
					assertEquals(row == 3 ? 0 : full / 4, area, 1e-6);
				if (row == 1)
					assertEquals(new Color(181, 75, 160), painter.getPaint());
				if (row == 2)
					assertNotEquals(new Color(181, 75, 160), painter.getPaint());
			}
		});
	}

	@Test
	public void resizeRecomputesAreaAndNarrowCellsHideNumbersWithoutEllipsis() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JTable table = new JTable(new Values());
			MyTableCellDefaultRenderer renderer = new MyTableCellDefaultRenderer(true, false, true);
			renderer.setGlyphType(MyTableCellDefaultRenderer.Glyph.Bipolar);
			table.getColumnModel().getColumn(0).setWidth(25);
			Component cell = renderer.getTableCellRendererComponent(table, -0.25, false, false, 1, 0);
			assertNull(find(cell, JLabel.class));
			render(cell, 25, 25);
			var glyph = find(cell, SizeEncodingChartPanel.class);
			var painter = glyph.getChartPainters().iterator().next();
			double before = painter.getRectangle().getWidth();
			render(cell, 60, 60);
			assertTrue(painter.getRectangle().getWidth() > before);
			table.getColumnModel().getColumn(0).setWidth(160);
			Component wide = renderer.getTableCellRendererComponent(table, -0.25, false, false, 1, 0);
			assertNotNull(find(wide, JLabel.class));
		});
	}

	private static void render(Component cell, int width, int height) {
		cell.setSize(width, height);
		cell.addNotify();
		layout(cell);
		var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		var g = image.createGraphics();
		try {
			cell.paint(g);
		} finally {
			g.dispose();
			cell.removeNotify();
		}
	}

	private static void layout(Component component) {
		if (component instanceof Container container) {
			container.doLayout();
			for (Component child : container.getComponents())
				layout(child);
		}
	}

	private static <T> T find(Component component, Class<T> type) {
		if (type.isInstance(component))
			return type.cast(component);
		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				T found = find(child, type);
				if (found != null)
					return found;
			}
		}
		return null;
	}

	private static class Values extends AbstractTableModel implements RelativeCellValueProvider {
		private final double[] values = {1, -0.25, 0.25, 0, Double.NaN};
		public int getRowCount() {
			return values.length;
		}
		public int getColumnCount() {
			return 2;
		}
		public Object getValueAt(int row, int col) {
			return col == 0 ? values[row] : 0.8;
		}
		public double getRelativeValueAt(int row, int col, boolean rowWise) {
			return 0.9;
		}
	}

}
