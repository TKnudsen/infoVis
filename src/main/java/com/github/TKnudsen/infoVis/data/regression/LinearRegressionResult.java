package com.github.TKnudsen.infoVis.data.regression;

/**
 * Immutable ordinary least-squares fit with an intercept, in original data units.
 * Undefined coefficients and R-squared are represented by NaN, not zero.
 *
 * @version 1.0
 * @since 2026
 */
public record LinearRegressionResult(long sampleSize, long excludedSamples, double slope, double intercept,
		double rSquared, double minimumX, double maximumX) {

	public boolean isDefined() {
		return sampleSize >= 2 && Double.isFinite(slope) && Double.isFinite(intercept)
				&& Double.isFinite(minimumX) && Double.isFinite(maximumX) && maximumX > minimumX;
	}

	public double predict(double x) {
		return isDefined() ? intercept + slope * x : Double.NaN;
	}
}
