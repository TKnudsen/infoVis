package com.github.TKnudsen.infoVis.view.panels.buttons.test;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Image;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.ComplexDataObject.model.tools.BufferedImageTools;
import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanels;
import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlot;

/**
 * Demo of {@link InfoVisChartPanels} buttons on a scatterplot: close removes
 * its own button, plus and minus report the action and repaint, and the icon
 * button toggles the point color.
 *
 * @version 1.0
 * @since 2026
 */
public class ChartPanelButtonsTester {

	public static void main(String[] args) {
		Random random = new Random(42);
		List<double[]> points = new ArrayList<>();
		for (int i = 0; i < 300; i++)
			points.add(new double[] { random.nextGaussian(), random.nextGaussian() });

		int[] plusCount = { 0 };
		int[] minusCount = { 0 };
		boolean[] colored = { false };

		ScatterPlot<double[]> scatterPlot = new ScatterPlot<>(points, p -> colored[0] ? Color.RED : Color.BLUE,
				p -> p[0], p -> p[1]);

		InfoVisChartPanels.addCloseButton(scatterPlot, () -> {
			System.out.println("close clicked: closing view");
			Window window = SwingUtilities.getWindowAncestor(scatterPlot);
			if (window != null)
				window.dispose();
		});
		InfoVisChartPanels.addPlusButton(scatterPlot, () -> {
			plusCount[0]++;
			System.out.println("plus clicked " + plusCount[0] + " times");
			scatterPlot.repaint();
		});
		InfoVisChartPanels.addMinusButton(scatterPlot, () -> {
			minusCount[0]++;
			System.out.println("minus clicked " + minusCount[0] + " times");
			scatterPlot.repaint();
		});
		InfoVisChartPanels.addFilterButton(scatterPlot, () -> {
			colored[0] = !colored[0];
			System.out.println("icon clicked: colored = " + colored[0]);
			scatterPlot.repaint();
		});

		JPanel all = new JPanel(new BorderLayout());
		all.add(scatterPlot, BorderLayout.CENTER);

		SVGFrameTools.dropSVGFrame(all, "InfoVisChartPanel buttons", 800, 600);
	}

	private static BufferedImage loadFilterIcon() {
		BufferedImage input = BufferedImageTools.loadBufferedImage(new File("icons/filterWhite.png"));
		if (input == null)
			throw new IllegalStateException("filter icon not found, start from the infoVis project folder");
		Image transparent = BufferedImageTools.setTransparentColor(input, Color.WHITE);
		return BufferedImageTools.toBufferedImage(transparent);
	}

	private static BufferedImage createIcon() {
		BufferedImage icon = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = icon.createGraphics();
		g.setColor(Color.WHITE);
		g.fillOval(3, 3, 12, 12);
		g.dispose();
		return icon;
	}
}
