package com.github.TKnudsen.infoVis.view.panels.scatterplot.test;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlots;
import com.github.TKnudsen.infoVis.view.ui.NimbusUITools;

import de.javagl.selection.SelectionModel;
import de.javagl.selection.SelectionModels;

/**
 * Executable gallery of positive, negative, weak and outlier-heavy relationships.
 * Select points in any panel to highlight the same observations in every panel.
 *
 * @version 1.0
 * @since 2026
 */
public final class ScatterPlotRegressionTester {

	private record Observation(double x, double positive, double negative, double weak, double extreme) {
	}

	private ScatterPlotRegressionTester() {
	}

	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			NimbusUITools.switchToNimbus();
			Random random = new Random(428);
			List<Observation> observations = new ArrayList<>();
			for (int i = 0; i < 250; i++) {
				double noise = random.nextGaussian() * 15;
				observations.add(new Observation(i, i * 2 + noise, 500 - i * 2 + noise,
						random.nextGaussian() * 100, i == 249 ? 20000 : i * 2 + noise));
			}
			SelectionModel<Observation> selection = SelectionModels.create();
			JPanel gallery = new JPanel(new GridLayout(2, 2, 8, 8));
			gallery.add(panel("Positive", observations, Observation::positive, selection));
			gallery.add(panel("Negative", observations, Observation::negative, selection));
			gallery.add(panel("Weak", observations, Observation::weak, selection));
			gallery.add(panel("Outlier-heavy: OLS uses the extreme value too", observations, Observation::extreme, selection));
			JPanel content = new JPanel(new BorderLayout(4, 4));
			content.add(gallery);
			JLabel selected = new JLabel("Click or rectangle-select points. Selection is linked; fits always use all observations.");
			selection.addSelectionListener(event -> selected.setText(selection.getSelection().size()
					+ " selected observations. Fits continue to use all observations."));
			content.add(selected, BorderLayout.SOUTH);
			SVGFrameTools.dropSVGFrame(content, "Scatterplot regression overlays", 1500, 950);
		});
	}

	private static JPanel panel(String title, List<Observation> observations,
			Function<Observation, Double> y, SelectionModel<Observation> selection) {
		var plot = ScatterPlots.create(observations, Observation::x, y,
				observation -> new Color(45, 135, 185, 150), true, selection);
		var regression = ScatterPlots.addLinearRegression(plot);
		JCheckBox visible = new JCheckBox(title + " — linear fit", true);
		visible.addActionListener(event -> regression.setVisible(visible.isSelected()));
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(visible, BorderLayout.NORTH);
		panel.add(plot);
		return panel;
	}
}
