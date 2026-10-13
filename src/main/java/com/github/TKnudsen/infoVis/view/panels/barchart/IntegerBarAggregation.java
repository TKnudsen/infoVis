package com.github.TKnudsen.infoVis.view.panels.barchart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * <p>
 * Aggregates integer-valued frequency distributions into adjacent intervals.
 * Bin widths follow the sequence 1, 2, 5, 10, 20, 50 and so on, keeping at most
 * the requested number of bars. Empty intervals are retained to preserve spacing
 * on the numerical domain. Each bin retains its observed source values for
 * caller-defined selection and styling; no application-specific color rules
 * are imposed. Callers can derive the maximum bar count from available pixels.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class IntegerBarAggregation {

	/**
	 * A half-open interval with its summed frequency and positive-frequency source
	 * values. The immutable values list is ordered numerically.
	 *
	 * @param lowerInclusive included lower bound
	 * @param upperExclusive excluded upper bound (long permits Integer.MAX_VALUE + 1)
	 * @param frequency summed frequency
	 * @param values observed integer values represented by this bin
	 */
	public record Bin(long lowerInclusive, long upperExclusive, double frequency, List<Integer> values) {
		public Bin {
			values = List.copyOf(values);
		}
	}

	private IntegerBarAggregation() {
	}

	/**
	 * Aggregates frequencies without modifying the input. Zero-frequency entries
	 * contribute to the domain extent but not to a bin's observed values. For one
	 * requested bar, the interval covers the entire domain even across zero.
	 *
	 * @param frequencies frequencies indexed by their integer values
	 * @param maximumBars positive upper bound on the number of returned bins
	 * @return immutable, numerically ordered bins, or an empty list for empty input
	 * @throws IllegalArgumentException for invalid bar counts, negative/non-finite
	 * frequencies or an overflowing frequency sum
	 * @throws NullPointerException for null input, keys or frequencies
	 */
	public static List<Bin> aggregate(Map<Integer, ? extends Number> frequencies, int maximumBars) {
		Objects.requireNonNull(frequencies, "frequencies");
		if (maximumBars < 1) throw new IllegalArgumentException("maximumBars must be positive");
		TreeMap<Integer, Double> sorted = new TreeMap<>();
		frequencies.forEach((value, frequency) -> {
			Objects.requireNonNull(value, "value");
			double count = Objects.requireNonNull(frequency, "frequency").doubleValue();
			if (!Double.isFinite(count) || count < 0)
				throw new IllegalArgumentException("Frequency must be finite and non-negative: " + count);
			sorted.put(value, count);
		});
		if (sorted.isEmpty()) return List.of();
		long min = sorted.firstKey(), max = sorted.lastKey();
		long width = 1;
		if (maximumBars > 1)
			while (Math.floorDiv(max, width) - Math.floorDiv(min, width) + 1 > maximumBars)
				width = nextWidth(width);
		else width = max - min + 1;
		long lower = maximumBars == 1 ? min : Math.floorDiv(min, width) * width;
		int size = (int) ((max - lower) / width + 1);
		double[] sums = new double[size];
		List<List<Integer>> members = new ArrayList<>(size);
		for (int i = 0; i < size; i++) members.add(new ArrayList<>());
		for (var entry : sorted.entrySet()) {
			int bin = (int) ((entry.getKey() - lower) / width);
			sums[bin] += entry.getValue();
			if (!Double.isFinite(sums[bin])) throw new IllegalArgumentException("Frequency sum overflow");
			if (entry.getValue() > 0) members.get(bin).add(entry.getKey());
		}
		List<Bin> bins = new ArrayList<>(size);
		for (int i = 0; i < size; i++)
			bins.add(new Bin(lower + i * width, lower + (i + 1L) * width, sums[i], members.get(i)));
		return List.copyOf(bins);
	}

	private static long nextWidth(long width) {
		long magnitude = 1;
		while (width / magnitude >= 10) magnitude *= 10;
		return width / magnitude == 1 ? 2 * magnitude : width / magnitude == 2 ? 5 * magnitude : 10 * magnitude;
	}
}
