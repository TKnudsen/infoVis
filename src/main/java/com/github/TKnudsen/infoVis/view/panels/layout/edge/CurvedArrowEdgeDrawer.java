package com.github.TKnudsen.infoVis.view.panels.layout.edge;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Rectangle2D;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.tools.EdgeTools;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationTheme;

/**
 * Default {@link EdgeDrawer}: a directed, curved, weight-alpha'd arrow via
 * {@link EdgeTools#drawDirectedEdge}. {@code curvature = 0} draws a straight
 * arrow, so this single implementation covers both the straight and curved
 * cases consumers have asked for -- no separate style/branch needed.
 *
 * @param <T> the node type
 * @version 1.02
 * @since 2026
 */
public class CurvedArrowEdgeDrawer<T> implements EdgeDrawer<T> {

	private double offsetRatio = 0.4;
	private double curvature = 0.05;
	private double arrowLengthRatio = 0.015;
	private float arrowBreadthRatio = 0.5f;
	/**
	 * {@code DisplayTools.drawCurvedArrow} draws with whatever stroke already
	 * happens to be set on the {@code Graphics2D} it's handed (typically a
	 * default 1px hairline) rather than one of its own -- without this, every
	 * edge renders at that default width regardless of how salient the caller
	 * actually wants edges to read.
	 */
	private float strokeWidth = 1.5f;
	private boolean drawLabels = false;
	private Function<Double, String> labelFormatter = weight -> String.format("%.2f", weight);
	/**
	 * Takes priority over {@link #labelFormatter} when set -- for a caller
	 * whose edge weight is already something else (e.g. normalized to [0,1] to
	 * drive alpha) and whose actual label text (e.g. a raw transition count)
	 * can't be recovered from that weight alone.
	 */
	private BiFunction<T, T, String> labelProvider;

	/** Diagonal (width+height) the {@link #arrowLengthRatio} is relative to -- typically the diagram's world size. */
	private double referenceSize = 1000;

	@Override
	public void draw(Graphics2D g2, T from, Rectangle2D fromRect, T to, Rectangle2D toRect, double weight,
			VisualizationTheme theme) {
		if (fromRect == null || toRect == null)
			return;

		String label = !drawLabels ? null : labelProvider != null ? labelProvider.apply(from, to) : labelFormatter.apply(weight);
		float arrowLength = (float) (referenceSize * arrowLengthRatio);

		Stroke previousStroke = g2.getStroke();
		try {
			g2.setStroke(new BasicStroke(strokeWidth));
			EdgeTools.drawDirectedEdge(g2, fromRect, toRect, offsetRatio, theme.getNeutralColor(), weight, curvature,
					arrowLength, arrowBreadthRatio, label);
		} finally {
			g2.setStroke(previousStroke);
		}
	}

	public double getOffsetRatio() {
		return offsetRatio;
	}

	public void setOffsetRatio(double offsetRatio) {
		this.offsetRatio = offsetRatio;
	}

	public double getCurvature() {
		return curvature;
	}

	/** 0 draws a straight arrow instead of a curved one. */
	public void setCurvature(double curvature) {
		this.curvature = curvature;
	}

	public double getArrowLengthRatio() {
		return arrowLengthRatio;
	}

	public void setArrowLengthRatio(double arrowLengthRatio) {
		this.arrowLengthRatio = arrowLengthRatio;
	}

	public void setReferenceSize(double referenceSize) {
		this.referenceSize = referenceSize;
	}

	public boolean isDrawLabels() {
		return drawLabels;
	}

	public void setDrawLabels(boolean drawLabels) {
		this.drawLabels = drawLabels;
	}

	public void setLabelFormatter(Function<Double, String> labelFormatter) {
		this.labelFormatter = labelFormatter;
	}

	/** @see #labelProvider */
	public void setLabelProvider(BiFunction<T, T, String> labelProvider) {
		this.labelProvider = labelProvider;
	}

	public float getStrokeWidth() {
		return strokeWidth;
	}

	/** @see #strokeWidth */
	public void setStrokeWidth(float strokeWidth) {
		this.strokeWidth = strokeWidth;
	}
}
