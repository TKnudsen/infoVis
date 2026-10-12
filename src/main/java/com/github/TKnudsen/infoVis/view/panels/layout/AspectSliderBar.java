package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;

import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

import de.javagl.layoutanalyzer.aspects.Aspect;

/**
 * A minimal, space-constrained alternative to javagl's own {@link
 * de.javagl.layoutanalyzer.ui.AspectPanel}: one bare {@link JSlider} per
 * {@link Aspect} in a single row, with no titled border, label row, or
 * quality chart -- {@code AspectPanel}'s own {@code TitledBorder} alone needs
 * more vertical space than a caller may have to spare (e.g. a thin strip
 * docked at the bottom of a diagram), and can't be suppressed through its
 * public API. Each aspect's name goes in its slider's tooltip instead of a
 * visible label.
 *
 * @version 1.0
 * @since 2026
 */
public class AspectSliderBar extends JPanel {

	private static final long serialVersionUID = 1L;

	public AspectSliderBar(List<Aspect> aspects) {
		super(new GridLayout(1, Objects.requireNonNull(aspects).size()));

		for (Aspect aspect : aspects)
			add(createSlider(aspect));
	}

	private static JSlider createSlider(Aspect aspect) {
		JSlider slider = new JSlider(0, 100, (int) Math.round(aspect.getWeight() * 100));
		slider.setToolTipText(aspect.getName());

		slider.addChangeListener(e -> {
			double weight = slider.getValue() / 100.0;
			if (weight != aspect.getWeight())
				aspect.setWeight(weight);
		});

		// keeps the slider in sync if the aspect's weight is changed from
		// elsewhere (e.g. a different steering UI on the same diagram)
		aspect.addListener(changedAspect -> SwingUtilities
				.invokeLater(() -> slider.setValue((int) Math.round(changedAspect.getWeight() * 100))));

		return slider;
	}
}
