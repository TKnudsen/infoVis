package com.github.TKnudsen.infoVis.view.panels.scatterplot;

import java.awt.BasicStroke;
import java.awt.Paint;
import java.beans.PropertyChangeListener;
import java.util.Objects;
import java.util.function.Function;

import org.apache.commons.math3.stat.regression.SimpleRegression;

import com.github.TKnudsen.infoVis.data.regression.LinearRegressionResult;
import com.github.TKnudsen.infoVis.view.painters.scatterplot.ScatterPlotRegressionPainter;

/**
 * Removable regression attachment for an existing scatterplot. Fits use Commons
 * Math OLS with an intercept. Axis-only updates do not refit; mapping changes do.
 * Call refresh after externally mutating data objects or stateful mappings.
 * Like the hosting Swing component, configure this attachment on the EDT.
 *
 * @param <T> the plotted observation type
 * @version 1.0
 * @since 2026
 */
public final class ScatterPlotRegression<T> implements AutoCloseable {

	private final ScatterPlot<T> plot;
	private final ScatterPlotRegressionPainter painter;
	private final PropertyChangeListener mappingListener = event -> refresh();
	private final Function<? super T, Double> fitX;
	private final Function<? super T, Double> fitY;
	private boolean closed;

	ScatterPlotRegression(ScatterPlot<T> plot, Function<? super T, Double> fitX,
			Function<? super T, Double> fitY) {
		this.plot = Objects.requireNonNull(plot);
		this.fitX = fitX;
		this.fitY = fitY;
		painter = new ScatterPlotRegressionPainter(plot::getXPositionEncodingFunction,
				plot::getYPositionEncodingFunction);
		refresh();
		plot.addChartPainter(painter);
		plot.addPropertyChangeListener("worldPositionMappings", mappingListener);
		plot.repaint();
	}

	/**
	 * Rebuilds the cached fit from finite observations, never from pixel positions.
	 * Explicit fit mappings must return the same axis units as the plotted data;
	 * they can bypass display-only clipping but must not change units.
	 */
	public void refresh() {
		if (closed)
			throw new IllegalStateException("Regression attachment is closed.");
		Function<? super T, Double> x = fitX == null ? plot.getWorldPositionMappingX() : fitX;
		Function<? super T, Double> y = fitY == null ? plot.getWorldPositionMappingY() : fitY;
		SimpleRegression regression = new SimpleRegression(true);
		long excluded = 0;
		double minimumX = Double.POSITIVE_INFINITY;
		double maximumX = Double.NEGATIVE_INFINITY;
		for (T observation : plot.getData()) {
			Double a = x.apply(observation);
			Double b = y.apply(observation);
			if (a == null || b == null || !Double.isFinite(a) || !Double.isFinite(b)) {
				excluded++;
				continue;
			}
			regression.addData(a, b);
			minimumX = Math.min(minimumX, a);
			maximumX = Math.max(maximumX, a);
		}
		if (regression.getN() == 0) {
			minimumX = Double.NaN;
			maximumX = Double.NaN;
		}
		double slope = regression.getSlope();
		double rSquared = regression.getTotalSumSquares() > 0 ? regression.getRSquare() : Double.NaN;
		painter.setResult(new LinearRegressionResult(regression.getN(), excluded, slope,
				regression.getIntercept(), rSquared, minimumX, maximumX));
		plot.repaint();
	}

	public LinearRegressionResult getResult() {
		return painter.getResult();
	}

	public ScatterPlotRegressionPainter getPainter() {
		return painter;
	}

	public void setVisible(boolean visible) {
		painter.setVisible(visible);
		plot.repaint();
	}

	public void setDrawAnnotation(boolean drawAnnotation) {
		painter.setDrawAnnotation(drawAnnotation);
		plot.repaint();
	}

	public void setLinePaint(Paint paint) {
		painter.setPaint(Objects.requireNonNull(paint));
		plot.repaint();
	}

	public void setLineStroke(BasicStroke stroke) {
		painter.setStroke(Objects.requireNonNull(stroke));
		plot.repaint();
	}

	@Override
	public void close() {
		if (closed)
			return;
		closed = true;
		plot.removePropertyChangeListener("worldPositionMappings", mappingListener);
		plot.removeChartPainter(painter);
		plot.repaint();
	}
}
