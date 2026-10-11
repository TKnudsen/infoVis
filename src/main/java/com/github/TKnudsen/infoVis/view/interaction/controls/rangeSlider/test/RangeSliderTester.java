package com.github.TKnudsen.infoVis.view.interaction.controls.rangeSlider.test;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.interaction.controls.rangeSlider.InfoVisRangeSlider;
import com.github.TKnudsen.infoVis.view.interaction.controls.rangeSlider.InfoVisRangeSliders;
import com.github.TKnudsen.infoVis.view.painters.boxplot.BoxPlotHorizontalPainter;
import com.github.TKnudsen.infoVis.view.panels.distribution1D.Distribution1DHorizontalPanel;
import com.github.TKnudsen.infoVis.view.panels.distribution1D.Distribution1DPanels;
import com.github.TKnudsen.infoVis.view.tools.ColorTools;
import com.github.TKnudsen.infoVis.view.tools.DisplayTools;
import com.github.TKnudsen.infoVis.view.visualChannels.ShapeAttributes;

import de.javagl.selection.SelectionModel;
import de.javagl.selection.SelectionModels;

/**
 * <p>
 * Demonstrates the same distribution with sliders above and below it. Changing
 * either slider synchronizes both selected bounds and the Swing adjusting state;
 * both distributions highlight the same selected values continuously.
 * </p>
 *
 * @version 2.0
 * @since 2026
 */
public class RangeSliderTester {

	/**
	 * Opens two synchronized distribution examples on the Swing event thread.
	 */
	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			List<Double> values = new ArrayList<>();
			for (int i = 0; i < 200; i++)
				values.add(Math.random() * 100);
			values.add(0.0);
			values.add(100.0);

			InfoVisRangeSlider above = new InfoVisRangeSlider(0, 100, 25, 75);
			InfoVisRangeSlider below = new InfoVisRangeSlider(0, 100, 25, 75);
			above.setFlipThumb(true);
			below.setFlipThumb(false);
			SelectionModel<Double> selectionModel = SelectionModels.create();
			boolean[] synchronizing = { false };
			boolean[] dragging = { false };
			ChangeListener synchronize = event -> {
				if (synchronizing[0])
					return;
				InfoVisRangeSlider source = (InfoVisRangeSlider) event.getSource();
				InfoVisRangeSlider destination = source == above ? below : above;
				String sliderName = source == above ? "Slider above" : "Slider below";
				if (source.getValueIsAdjusting()) {
					System.out.printf("ADJUSTING: %s [%d, %d]; getValueIsAdjusting() = true; continuous update%n",
							sliderName, source.getValue(), source.getHighValue());
				} else if (dragging[0]) {
					System.out.printf("ADJUSTMENT FINISHED: %s [%d, %d]; getValueIsAdjusting() = false; final update%n",
							sliderName, source.getValue(), source.getHighValue());
				}
				dragging[0] = source.getValueIsAdjusting();
				synchronizing[0] = true;
				try {
					destination.getModel().setRangeProperties(source.getValue(), source.getExtent(),
							source.getMinimum(), source.getMaximum(), source.getValueIsAdjusting());
					Predicate<Number> predicate = InfoVisRangeSliders.predicate(source);
					List<Double> selected = new ArrayList<>();
					for (Double value : values)
						if (predicate.test(value))
							selected.add(value);
					selectionModel.setSelection(selected);
				} finally {
					synchronizing[0] = false;
				}
			};
			above.addChangeListener(synchronize);
			below.addChangeListener(synchronize);

			JPanel contentPane = new JPanel(new GridLayout(2, 1, 0, 12));
			for (InfoVisRangeSlider slider : new InfoVisRangeSlider[] { above, below }) {
				JPanel example = new JPanel(new BorderLayout());
				example.setBorder(BorderFactory.createTitledBorder(slider == above
						? "Slider above — synchronized selection" : "Slider below — synchronized selection"));
				example.add(slider, slider == above ? BorderLayout.NORTH : BorderLayout.SOUTH);
				Distribution1DHorizontalPanel<Double> distribution = (Distribution1DHorizontalPanel<Double>)
						Distribution1DPanels.createForDoubles(values, false);
				distribution.setPositionEncodingFunction(slider.getXPositionEncodingFunction());
				distribution.setShowTrianglesForSelection(false);
				BoxPlotHorizontalPainter boxPlot = new BoxPlotHorizontalPainter(values);
				boxPlot.setXPositionEncodingFunction(slider.getXPositionEncodingFunction());
				boxPlot.setBackgroundPaint(null);
				boxPlot.setPaint(ColorTools.setAlpha(Color.GRAY, 0.66f));
				distribution.addChartPainter(boxPlot);
				Distribution1DPanels.addInteraction(distribution, selectionModel,
						new ShapeAttributes(Color.BLUE, DisplayTools.standardStroke));
				example.add(distribution, BorderLayout.CENTER);
				contentPane.add(example);
			}
			synchronize.stateChanged(new ChangeEvent(above));
			SVGFrameTools.dropSVGFrame(contentPane, "Synchronized Range Sliders", 800, 450);
		});
	}
}
