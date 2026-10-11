package com.github.TKnudsen.infoVis.view.tools.test;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.boxplot.BoxPlotHorizontalPainter;
import com.github.TKnudsen.infoVis.view.painters.boxplot.BoxPlotVerticalPainter;
import com.github.TKnudsen.infoVis.view.painters.boxplot.RadialBoxplotPainter;
import com.github.TKnudsen.infoVis.view.painters.color.ColorHuePainter;
import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramMetric;
import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramPainter;
import com.github.TKnudsen.infoVis.view.painters.glyph.HashCodePainter;
import com.github.TKnudsen.infoVis.view.painters.grid.Grid2DCircularPainter;
import com.github.TKnudsen.infoVis.view.painters.radial.RadarChartPainter;
import com.github.TKnudsen.infoVis.view.painters.scatterplot.CategoricalYAxisScatterplotPainter;
import com.github.TKnudsen.infoVis.view.painters.scatterplot.ScatterPlotPainter;
import com.github.TKnudsen.infoVis.view.painters.trajectory.TrajectoryPainter;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanel;
import com.github.TKnudsen.infoVis.view.panels.QuadraticPanel;
import com.github.TKnudsen.infoVis.view.tools.DisplayTools;
import com.github.TKnudsen.infoVis.view.ui.NimbusUITools;

/**
 * <p>
 * Assembles the infoVis painters that call DisplayTools.drawPoint for manual
 * inspection of point sizes, outlines, and selected or highlighted markers.
 * Repeatable synthetic data allows comparing appearances after later revisions.
 * A reference panel demonstrates all four overloads with the same size argument.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class DisplayPointPaintersTester {

	/**
	 * Opens the painter assembly with Nimbus and SVGFrame theme and font controls.
	 *
	 * @param args unused command-line arguments
	 */
	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			NimbusUITools.switchToNimbus();
			JPanel content = new JPanel(new BorderLayout());
			content.add(new JLabel("Inspect marker sizes and outlines; scroll to see every painter."),
					BorderLayout.NORTH);
			JScrollPane scroll = new JScrollPane(createAssembly());
			scroll.getVerticalScrollBar().setUnitIncrement(24);
			content.add(scroll, BorderLayout.CENTER);
			SVGFrameTools.dropSVGFrame(content, "DisplayTools drawPoint - painter inspection", 1180, 850);
		});
	}

	/**
	 * Builds the actual caller examples and the overload reference with fixed data.
	 */
	private static JPanel createAssembly() {
		JPanel grid = new JPanel(new GridLayout(0, 3, 10, 10));
		grid.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		grid.add(card("Four drawPoint overloads", "Size argument 12: int diameter / double radius", reference()));

		List<Point2D.Double> points = new ArrayList<>();
		Random random = new Random(42);
		for (int i = 0; i < 24; i++)
			points.add(new Point2D.Double(i, 0.5 + 0.3 * Math.sin(i * 0.6) + random.nextDouble() * 0.1));
		ScatterPlotPainter<Point2D.Double> scatter = new ScatterPlotPainter<>(points, p -> new Color(45, 110, 160),
				Point2D::getX, Point2D::getY);
		scatter.setSelectedFunction(p -> points.indexOf(p) % 7 == 0);
		scatter.setHighlightedFunction(p -> p == points.get(10));
		grid.add(card("ScatterPlotPainter", "Double, no paint: normal / selected / highlighted", new InfoVisChartPanel(scatter)));
		TrajectoryPainter<Point2D.Double> trajectory = new TrajectoryPainter<>(points, p -> new Color(45, 110, 160),
				Point2D::getX, Point2D::getY);
		trajectory.setSelectedFunction(p -> p == points.get(12));
		grid.add(card("TrajectoryPainter", "Double, no paint: blue start / orange end / selection", new InfoVisChartPanel(trajectory)));

		CategoricalYAxisScatterplotPainter<Point2D.Double> categorical = new CategoricalYAxisScatterplotPainter<>(
				points, p -> p.x % 2 == 0 ? new Color(45, 110, 160) : new Color(180, 95, 45),
				Point2D::getX, p -> p.x % 2 == 0 ? "A" : "B");
		categorical.setSelectedFunction(p -> points.indexOf(p) % 7 == 0);
		grid.add(card("CategoricalYAxisScatterplotPainter", "Double, no paint: normal and selected dots", new InfoVisChartPanel(categorical)));

		double[] values = new double[100];
		for (int i = 0; i < values.length; i++)
			values[i] = i < 3 ? -2 - i : i > 96 ? 4 + i - 97 : 0.7 + random.nextDouble() * 0.6;
		BoxPlotHorizontalPainter horizontal = new BoxPlotHorizontalPainter(values);
		BoxPlotVerticalPainter vertical = new BoxPlotVerticalPainter(values);
		grid.add(card("BoxPlotHorizontalPainter", "Int, no paint: inspect the small outlier outlines", new InfoVisChartPanel(horizontal)));
		grid.add(card("BoxPlotVerticalPainter", "Int, no paint: same data, vertical outlier outlines", new InfoVisChartPanel(vertical)));
		grid.add(card("RadialBoxplotPainter", "Double + paint: inspect concentric ring sizes", new QuadraticPanel(new InfoVisChartPanel(new RadialBoxplotPainter(values)))));

		double[][] sizes = {{0.05, 0.2, 0.5, 1}, {1, 0.5, 0.2, 0.05}};
		Color[][] colors = new Color[2][4];
		for (int row = 0; row < colors.length; row++)
			for (int col = 0; col < colors[row].length; col++)
				colors[row][col] = new Color(45 + 35 * col, 100 + 35 * row, 160);
		grid.add(card("Grid2DCircularPainter", "Double, no paint: circle sizes relative to their cells", new InfoVisChartPanel(new Grid2DCircularPainter(sizes, colors))));
		RadarChartPainter radar = new RadarChartPainter(new double[] {0.4, 0.8, 0.6, 0.9, 0.5, 0.7});
		grid.add(card("RadarChartPainter", "Double + paint: inspect the vertex markers", new QuadraticPanel(new InfoVisChartPanel(radar))));
		grid.add(card("HashCodePainter", "Double, no paint: inspect the central circle", new QuadraticPanel(new InfoVisChartPanel(new HashCodePainter(123456789, 7)))));
		double[] hues = new double[36];
		for (int i = 0; i < hues.length; i++)
			hues[i] = 0.3 + 0.7 * Math.abs(Math.sin(i * 0.3));
		grid.add(card("ColorHuePainter", "Double + paint: size zero falls back to radius 1", new QuadraticPanel(new InfoVisChartPanel(new ColorHuePainter(hues)))));

		DendrogramPainter<Integer> dendrogram = new DendrogramPainter<>(0,
				n -> n < 7 ? List.of(n * 2 + 1, n * 2 + 2) : List.of(), new DendrogramMetric<Integer>() {
					@Override
					public double value(Integer leaf) {
						return 1 + leaf % 3;
					}

					@Override
					public double aggregate(List<Double> childValues) {
						return childValues.stream().mapToDouble(Double::doubleValue).sum();
					}
				});
		dendrogram.setAggregationLevel(3);
		dendrogram.setShowChildNodeIndicators(true);
		dendrogram.setFillColorFunction(n -> new Color(45, 110, 160));
		dendrogram.setFilteredFunction(n -> n == 4);
		dendrogram.setSelectedFunction(n -> n == 3);
		grid.add(card("DendrogramPainter", "Double + paint: frontier / indicators / filtered outline", new InfoVisChartPanel(dendrogram)));
		return grid;
	}

	/**
	 * Labels a painter example without changing its point-size settings.
	 */
	private static JPanel card(String title, String note, JPanel view) {
		JPanel card = new JPanel(new BorderLayout(0, 6));
		card.setBorder(BorderFactory.createTitledBorder(title));
		card.setPreferredSize(new Dimension(360, 290));
		card.add(new JLabel("<html>" + note + "</html>"), BorderLayout.NORTH);
		card.add(view, BorderLayout.CENTER);
		return card;
	}

	/**
	 * Shows filled and outlined points for each overload using a size argument of 12.
	 */
	private static JPanel reference() {
		return new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics graphics) {
				super.paintComponent(graphics);
				Graphics2D g = (Graphics2D) graphics.create();
				try {
					g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
					g.setStroke(new BasicStroke(1));
					String[] labels = {"int, no paint", "int + paint", "double, no paint", "double + paint"};
					for (int row = 0; row < labels.length; row++) {
						int y = 28 + row * 45;
						g.setColor(getForeground());
						g.drawString(labels[row], 8, y + 4);
						g.setColor(new Color(45, 110, 160));
						int x = Math.max(170, getWidth() - 95);
						if (row == 0) {
							DisplayTools.drawPoint(g, x, y, 12, true);
							DisplayTools.drawPoint(g, x + 45, y, 12, false);
						} else if (row == 1) {
							DisplayTools.drawPoint(g, x, y, 12, Color.ORANGE, true);
							DisplayTools.drawPoint(g, x + 45, y, 12, Color.ORANGE, false);
						} else if (row == 2) {
							DisplayTools.drawPoint(g, (double) x, (double) y, 12.0, true);
							DisplayTools.drawPoint(g, (double) x + 45, (double) y, 12.0, false);
						} else {
							DisplayTools.drawPoint(g, (double) x, (double) y, 12.0, Color.ORANGE, true);
							DisplayTools.drawPoint(g, (double) x + 45, (double) y, 12.0, Color.ORANGE, false);
						}
					}
				} finally {
					g.dispose();
				}
			}
		};
	}
}
