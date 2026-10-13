package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.function.DoubleFunction;

import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;

import de.javagl.layoutanalyzer.QualityDataRecorder;
import de.javagl.viewer.MouseControl;
import de.javagl.viewer.functions.FunctionPanel;
import de.javagl.layoutanalyzer.utils.Colors;

/**
 * A live min/max/avg chart for one {@link QualityDataRecorder}, built
 * directly on javagl's lower-level {@code FunctionPanel} rather than on
 * {@code de.javagl.layoutanalyzer.ui.QualityDataPanel} -- that higher-level
 * widget always attaches a hover-value legend whose background (a
 * hardcoded, semi-opaque white box painted by a package-private {@code
 * LegendPainter}) has no exposed API to reduce its alpha or theme it, and it
 * visibly overplots the lines on a dark background. Here the legend is
 * opt-in (a small checkbox, off by default) and, since it is attached by
 * simply re-adding the same functions with/without a {@code
 * LegendProvider}, the lines themselves are unaffected either way.
 *
 * @version 1.0
 * @since 2026
 */
public class QualityChartPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final FunctionPanel functionPanel = new FunctionPanel();

	private final DoubleFunction<Double> minFunction;
	private final DoubleFunction<Double> maxFunction;
	private final DoubleFunction<Double> avgFunction;
	private final Color color;

	public QualityChartPanel(String name, int colorIndex, QualityDataRecorder recorder) {
		super(new BorderLayout());

		this.color = Colors.getColor(colorIndex);
		this.minFunction = recorder.getMinQualityFunction();
		this.maxFunction = recorder.getMaxQualityFunction();
		this.avgFunction = recorder.getAvgQualityFunction();

		TitledBorder titledBorder = new TitledBorder(name);
		titledBorder.setTitleColor(color);
		setBorder(titledBorder);

		functionPanel.setResizingContents(true);
		functionPanel.setMouseControl(zoomOnlyMouseControl());
		functionPanel.setDisplayedWorldArea(new Rectangle2D.Double(-0.2, -0.2, 1.2, 1.8));

		JCheckBox legendCheckBox = new JCheckBox("Legend");
		legendCheckBox.addActionListener(e -> rebuildFunctions(legendCheckBox.isSelected()));

		JPanel header = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		header.add(legendCheckBox);

		add(header, BorderLayout.NORTH);
		add(functionPanel, BorderLayout.CENTER);

		rebuildFunctions(false);
	}

	private void rebuildFunctions(boolean withLegend) {
		functionPanel.clearFunctions();

		Color translucent = Colors.getColorWithAlpha(color, 0.25);
		if (withLegend) {
			functionPanel.addFunctionWithValueLegend(minFunction, translucent, "Min");
			functionPanel.addFunctionWithValueLegend(maxFunction, translucent, "Max");
			functionPanel.addFunctionWithValueLegend(avgFunction, color, "Avg");
		} else {
			functionPanel.addFunction(minFunction, translucent);
			functionPanel.addFunction(maxFunction, translucent);
			functionPanel.addFunction(avgFunction, color);
		}
	}

	private static MouseControl zoomOnlyMouseControl() {
		return new ZoomMouseControl();
	}

	/** Mirrors javagl's own {@code QualityDataRecorderPanel.SimpleMouseControl}: mouse-wheel-only Y zoom. */
	private static class ZoomMouseControl extends MouseAdapter implements MouseControl {
		private static final double ZOOMING_SPEED = 0.15;

		@Override
		public void mouseWheelMoved(MouseWheelEvent e) {
			FunctionPanel source = (FunctionPanel) e.getSource();
			double d = Math.pow(1 + ZOOMING_SPEED, e.getWheelRotation()) - 1;
			double factorY = 1.0 + d;
			Point2D p = source.getWorldToScreen().transform(new Point2D.Double(0, 0), null);
			source.zoom(p.getX(), p.getY(), 1.0, factorY);
		}
	}

	public void setFunctionPanelBackground(Color background) {
		functionPanel.setBackground(background);
	}
}
