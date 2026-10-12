package com.github.TKnudsen.infoVis.view.panels.test;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.panels.SlideOutPanel;
import com.github.TKnudsen.infoVis.view.panels.SlideOutPanel.Edge;

/**
 * Four {@link SlideOutPanel}s side by side in a 2x2 grid, one per {@link Edge}
 * -- click any handle tab (the small bar docked at that cell's own edge) to
 * slide its drawer in/out and compare all four orientations at once.
 *
 * @version 1.0
 * @since 2026
 */
public class SlideOutPanelTester {

	public static void main(String[] args) {
		JPanel grid = new JPanel(new GridLayout(2, 2, 8, 8));
		grid.add(demo(Edge.NORTH));
		grid.add(demo(Edge.EAST));
		grid.add(demo(Edge.WEST));
		grid.add(demo(Edge.SOUTH));

		SVGFrameTools.dropSVGFrame(grid, "SlideOutPanel -- one per edge", 500, 500);
	}

	private static JPanel demo(Edge edge) {
		JLabel underneathLabel = new JLabel("underneath (" + edge + ")", SwingConstants.CENTER);
		underneathLabel.setOpaque(true);
		underneathLabel.setBackground(new Color(45, 45, 45));
		underneathLabel.setForeground(Color.LIGHT_GRAY);

		JLabel contentLabel = new JLabel("drawer content", SwingConstants.CENTER);
		contentLabel.setOpaque(true);
		contentLabel.setBackground(new Color(70, 110, 150));
		contentLabel.setForeground(Color.WHITE);
		contentLabel.setPreferredSize(new Dimension(120, 120));

		SlideOutPanel slideOutPanel = new SlideOutPanel(underneathLabel, contentLabel, edge);

		JPanel cell = new JPanel(new java.awt.BorderLayout());
		cell.setBorder(BorderFactory.createTitledBorder(edge.toString()));
		cell.add(slideOutPanel, java.awt.BorderLayout.CENTER);
		return cell;
	}
}
