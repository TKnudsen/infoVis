package com.github.TKnudsen.infoVis.view.painters.parallelCoordinates;

import java.awt.Paint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunction;

/**
 * <p>
 * Static helper methods and factories for {@link ParallelCoordinatesPainter}.
 * </p>
 *
 * @version 1.1
 */
public class ParallelCoordinatesPainters {

	public static <T> List<T> getData(ParallelCoordinatesPainter<T> parallelCoordinatesPainter) {
		return parallelCoordinatesPainter.data;
	}

	/**
	 * Creates a painter for a single sampled vector, one axis per dimension. All
	 * axes share the vector's global value range, so a single vector does not
	 * collapse to zero-width axes.
	 *
	 * @param vector the sampled values, one per dimension
	 * @param color  the paint of the polyline
	 * @return painter for the single vector
	 */
	public static ParallelCoordinatesPainter<double[]> forVector(double[] vector, Paint color) {
		ParallelCoordinatesPainter<double[]> painter = new ParallelCoordinatesPainter<>(
				Collections.singletonList(vector), v -> color, dimensionMappings(vector.length));

		double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
		for (double v : vector) {
			min = Math.min(min, v);
			max = Math.max(max, v);
		}

		List<IPositionEncodingFunction> axes = new ArrayList<>(vector.length);
		for (int i = 0; i < vector.length; i++)
			axes.add(new PositionEncodingFunction(min, max, 0d, 1d, true));
		painter.setYPositionEncodingFunctions(axes);

		return painter;
	}

	/**
	 * Creates a painter for a bundle of sampled vectors. Axes are scaled per
	 * dimension from the bundle's values.
	 *
	 * @param vectors      the sampled vectors, all of the same length
	 * @param colorMapping paint per vector
	 * @return painter for the bundle
	 */
	public static ParallelCoordinatesPainter<double[]> forVectors(List<double[]> vectors,
			Function<double[], ? extends Paint> colorMapping) {
		int dimensions = vectors.isEmpty() ? 0 : vectors.get(0).length;
		return new ParallelCoordinatesPainter<>(vectors, colorMapping, dimensionMappings(dimensions));
	}

	private static List<Function<? super double[], Double>> dimensionMappings(int dimensions) {
		List<Function<? super double[], Double>> mappings = new ArrayList<>(dimensions);
		for (int i = 0; i < dimensions; i++) {
			final int dimension = i;
			mappings.add(v -> v[dimension]);
		}
		return mappings;
	}
}
