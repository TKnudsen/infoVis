package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;

import de.javagl.layoutanalyzer.QualityDataRecorder;
import de.javagl.layoutanalyzer.aspects.Aspect;
import de.javagl.layoutanalyzer.quality.ForceLengthQualityMeasure;
import de.javagl.layoutanalyzer.quality.QualityMeasure;
import de.javagl.layoutanalyzer.ui.AspectPanel;

/**
 * Interactive, collapsible steering panel for a {@link NodeLinkDiagram}'s
 * declutter physics: a compact, always-visible row of javagl's weight
 * sliders ({@link AspectPanel}, one per {@link Aspect}), with an "Extend"
 * toggle that grows the panel to additionally show each aspect's live
 * min/max/avg force-quality chart ({@link QualityChartPanel}) beneath its
 * slider. Meant to be docked inline (e.g. {@code BorderLayout.SOUTH}) rather
 * than shown in a separate window, so the sliders stay reachable at all
 * times and the charts are opt-in screen space.
 *
 * <p>
 * The sliders are javagl's own {@link AspectPanel}, unmodified. The charts
 * are {@link QualityChartPanel} rather than javagl's {@code
 * QualityDataPanel}/{@code QualityDataRecorderPanel} -- those always attach
 * a hover-value legend with a hardcoded, non-themeable, semi-opaque white
 * background with no exposed way to reduce its alpha, which visibly
 * overplots the lines on a dark theme; {@link QualityChartPanel} makes that
 * legend an opt-in checkbox instead, off by default.
 * </p>
 *
 * @version 3.0
 * @since 2026
 */
public class LayoutSteeringPanel<T> extends JPanel {

	private static final long serialVersionUID = 1L;

	/**
	 * Covers roughly the last 30 seconds of layout steps at {@code
	 * LayouterTask}'s default 10ms step delay (~100 steps/sec). A much smaller
	 * queue made the charts look static: the entire visible window scrolled
	 * past within a second or two of convergence, so only the already-flat
	 * post-convergence plateau was ever on screen.
	 */
	private static final int QUALITY_QUEUE_SIZE = 3000;

	private final JPanel globalStrengthRow = new JPanel(new BorderLayout());
	private final JPanel sliderRow = new JPanel(new GridLayout(1, 0));
	private final JPanel chartsRow = new JPanel(new GridLayout(1, 0));
	private final JToggleButton extendButton = new JToggleButton("Extend Controls");
	private JSplitPane innerSplitPane;

	private final List<QualityChartPanel> qualityChartPanels = new ArrayList<>();
	private final List<Consumer<Boolean>> extendListeners = new ArrayList<>();

	/** Each aspect's weight as configured when this panel was built -- the reference point {@link #globalStrengthSlider} scales from. */
	private final Map<Aspect, Double> baseWeights = new HashMap<>();
	private final JSlider globalStrengthSlider = new JSlider(0, 200, 100);

	public LayoutSteeringPanel(NodeLinkDiagram<T> diagram) {
		super(new BorderLayout());
		Objects.requireNonNull(diagram, "diagram must not be null");

		List<Aspect> aspects = diagram.getAspects();
		for (Aspect aspect : aspects)
			baseWeights.put(aspect, aspect.getWeight());

		// ForceLengthQualityMeasure's default min/maxForceLength (0, 0.5) is
		// calibrated for javagl's own unit-scale ([0,1]) demo world; NodeLinkDiagram
		// uses a world hundreds of units wide, so force magnitudes routinely blow
		// past 0.5 and the quality would permanently clamp to 0 -- scale the range
		// to the diagram's actual world size instead.
		double maxForceLength = Math.min(diagram.getWorldWidth(), diagram.getWorldHeight()) * 0.1;

		int colorIndex = 0;
		for (Aspect aspect : aspects) {
			QualityMeasure qualityMeasure = new ForceLengthQualityMeasure(aspect, 0.0, maxForceLength);
			QualityDataRecorder recorder = new QualityDataRecorder(QUALITY_QUEUE_SIZE);
			QualityChartPanel qualityChartPanel = new QualityChartPanel(aspect.getName() + " - Force Length Quality",
					colorIndex++, recorder);
			qualityChartPanels.add(qualityChartPanel);

			// FunctionPanel (the chart's actual rendering surface) only redraws when
			// Swing's repaint manager is triggered by some other event (mouse
			// movement, resize) -- it never repaints itself just because the
			// recorder's data changed, so an explicit repaint per layout step is
			// needed here.
			diagram.addLayouterListener(layouterData -> {
				recorder.record(qualityMeasure.computeQualityData(diagram.getLayoutObjects(), layouterData));
				qualityChartPanel.repaint();
			});

			sliderRow.add(new AspectPanel(aspect));
			chartsRow.add(qualityChartPanel);
		}

		globalStrengthRow.add(new JLabel("Global Force Strength"), BorderLayout.WEST);
		globalStrengthRow.add(globalStrengthSlider, BorderLayout.CENTER);

		// scales every aspect's weight from its own base value (the weight it had
		// when this panel was built), not from its current value -- moving an
		// individual aspect's own slider afterward still works for fine-tuning,
		// but moving this slider again later resets every aspect back to
		// base * (this slider's percentage), discarding those individual tweaks
		globalStrengthSlider.addChangeListener(e -> {
			double factor = globalStrengthSlider.getValue() / 100.0;
			for (Aspect aspect : aspects)
				aspect.setWeight(baseWeights.get(aspect) * factor);
		});

		add(globalStrengthRow, BorderLayout.NORTH);
		add(sliderRow, BorderLayout.CENTER);

		extendButton.addActionListener(e -> {
			boolean extended = extendButton.isSelected();
			if (extended) {
				extendButton.setText("Collapse Controls");
				remove(sliderRow);

				innerSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sliderRow, chartsRow);
				innerSplitPane.setResizeWeight(0.3);
				innerSplitPane.setContinuousLayout(true);
				innerSplitPane.setBorder(null);
				add(innerSplitPane, BorderLayout.CENTER);
			} else {
				extendButton.setText("Extend Controls");
				remove(innerSplitPane);
				innerSplitPane = null;

				add(sliderRow, BorderLayout.CENTER);
			}

			revalidate();
			repaint();

			for (Consumer<Boolean> listener : extendListeners)
				listener.accept(extended);
		});
	}

	/**
	 * The button that extends/collapses this panel -- not added to this
	 * panel's own layout, so a host (e.g. {@link #addExtendListener}'s
	 * {@code JSplitPane} caller) can dock it wherever makes sense for its own
	 * layout (e.g. alongside other top-of-view controls) instead of it taking
	 * up space inside this panel.
	 */
	public JToggleButton getExtendButton() {
		return extendButton;
	}

	/**
	 * Notified with {@code true}/{@code false} right after the panel is
	 * extended/collapsed (and already revalidated) -- e.g. so a host embedding
	 * this panel inside a {@code JSplitPane} can move the divider to actually
	 * reveal the newly-grown content instead of leaving it clipped behind a
	 * divider position sized for the collapsed state.
	 */
	public void addExtendListener(Consumer<Boolean> listener) {
		extendListeners.add(Objects.requireNonNull(listener));
	}

	public boolean isExtended() {
		return extendButton.isSelected();
	}

	/**
	 * When extended, reports double the collapsed (sliders-only) preferred
	 * height, rather than the sum of the sliders' and the (freely user-resized,
	 * via the inner split pane) charts' own preferred sizes -- a host reading
	 * this to size a surrounding split pane (e.g. {@link NodeLinkDiagramPanel})
	 * needs a stable, predictable target height on extend, not one that drifts
	 * with however the user last dragged the inner divider.
	 */
	@Override
	public Dimension getPreferredSize() {
		Dimension sliderSize = sliderRow.getPreferredSize();
		int globalRowHeight = globalStrengthRow.getPreferredSize().height;
		int collapsedHeight = globalRowHeight + sliderSize.height;

		if (!isExtended())
			return new Dimension(sliderSize.width, collapsedHeight);

		return new Dimension(sliderSize.width, globalRowHeight + sliderSize.height * 2);
	}

	/** Applies the given background to every quality chart, for dark-theme integration. */
	public void setChartBackground(Color background) {
		for (QualityChartPanel qualityChartPanel : qualityChartPanels)
			qualityChartPanel.setFunctionPanelBackground(background);
	}
}
