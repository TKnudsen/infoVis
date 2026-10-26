package com.github.TKnudsen.infoVis.view.painters.scatterplot;

import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import com.github.TKnudsen.infoVis.data.regression.LinearRegressionResult;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;

/**
 * Optional regression overlay. Painting uses a cached fit and the current axis
 * transformations, and never performs statistical fitting. The line is clipped
 * to the viewport and restricted to the observed x range (no extrapolation).
 *
 * @version 1.0
 * @since 2026
 */
public class ScatterPlotRegressionPainter extends ChartPainter {

	private final Supplier<IPositionEncodingFunction> xAxis;
	private final Supplier<IPositionEncodingFunction> yAxis;
	private LinearRegressionResult result = new LinearRegressionResult(0, 0, Double.NaN, Double.NaN,
			Double.NaN, Double.NaN, Double.NaN);
	private boolean visible = true;
	private boolean drawAnnotation = true;

	public ScatterPlotRegressionPainter(Supplier<IPositionEncodingFunction> xAxis,
			Supplier<IPositionEncodingFunction> yAxis) {
		this.xAxis = Objects.requireNonNull(xAxis);
		this.yAxis = Objects.requireNonNull(yAxis);
	}

	@Override
	public void draw(Graphics2D graphics) {
		Rectangle2D rectangle = getRectangle();
		if (!visible || rectangle == null || rectangle.isEmpty())
			return;
		Graphics2D layer = (Graphics2D) graphics.create();
		try {
			super.draw(layer);
			layer.clip(rectangle);
			layer.setPaint(getPaint());
			layer.setStroke(getStroke());
			IPositionEncodingFunction x = xAxis.get();
			IPositionEncodingFunction y = yAxis.get();
			if (result.isDefined() && x != null && y != null) {
				double low = Math.max(result.minimumX(), x.getMinWorldValue().doubleValue());
				double high = Math.min(result.maximumX(), x.getMaxWorldValue().doubleValue());
				// Sampling also follows nonlinear axis transformations without refitting.
				for (int i = 0; low < high && i < 64; i++) {
					double a = low + (high - low) * i / 64;
					double c = low + (high - low) * (i + 1) / 64;
					double ax = x.apply(a);
					double ay = y.apply(result.predict(a));
					double cx = x.apply(c);
					double cy = y.apply(result.predict(c));
					if (Double.isFinite(ax) && Double.isFinite(ay) && Double.isFinite(cx) && Double.isFinite(cy))
						layer.draw(new Line2D.Double(ax, ay, cx, cy));
				}
			}
			if (drawAnnotation) {
				layer.setFont(getFont());
				layer.setPaint(getFontColor());
				layer.drawString(getAnnotation(), (float) rectangle.getMinX() + 7,
						(float) rectangle.getMinY() + layer.getFontMetrics().getAscent() + 5);
			}
		} finally {
			layer.dispose();
		}
	}

	public String getAnnotation() {
		if (!result.isDefined())
			return "Linear fit unavailable | n = " + result.sampleSize() + " | excluded = " + result.excludedSamples();
		String rSquared = Double.isFinite(result.rSquared())
				? String.format(Locale.ROOT, "%.3f", result.rSquared()) : "NA";
		return String.format(Locale.ROOT, "OLS: slope = %.4g | intercept = %.4g | R² = %s | n = %d | excluded = %d",
				result.slope(), result.intercept(), rSquared, result.sampleSize(), result.excludedSamples());
	}

	public LinearRegressionResult getResult() {
		return result;
	}

	public void setResult(LinearRegressionResult result) {
		this.result = Objects.requireNonNull(result);
	}

	public boolean isVisible() {
		return visible;
	}

	public void setVisible(boolean visible) {
		this.visible = visible;
	}

	public boolean isDrawAnnotation() {
		return drawAnnotation;
	}

	public void setDrawAnnotation(boolean drawAnnotation) {
		this.drawAnnotation = drawAnnotation;
	}
}
