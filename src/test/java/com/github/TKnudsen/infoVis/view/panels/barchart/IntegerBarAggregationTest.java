package com.github.TKnudsen.infoVis.view.panels.barchart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

/**
 * Tests conservation, interval membership, gaps and integer-domain boundaries.
 *
 * @version 1.0
 * @since 2026
 */
public class IntegerBarAggregationTest {
	@Test public void conservesCountsAndMembershipWithinTheBarBudget() {
		Map<Integer, Double> source = new TreeMap<>();
		for (int i = 0; i < 300; i++) source.put(i, 2.0);
		var bins = IntegerBarAggregation.aggregate(source, 20);
		assertTrue(bins.size() <= 20);
		assertEquals(600, bins.stream().mapToDouble(IntegerBarAggregation.Bin::frequency).sum(), 0);
		assertEquals(300, bins.stream().mapToInt(bin -> bin.values().size()).sum());
		for (var bin : bins) for (int value : bin.values())
			assertTrue(value >= bin.lowerInclusive() && value < bin.upperExclusive());
		assertThrows(UnsupportedOperationException.class, () -> bins.clear());
	}

	@Test public void retainsEmptyIntervalsInsteadOfCompressingNumericalGaps() {
		var bins = IntegerBarAggregation.aggregate(Map.of(0, 1, 10, 3), 20);
		assertEquals(11, bins.size());
		assertEquals(0, bins.get(5).frequency(), 0);
		assertTrue(bins.get(5).values().isEmpty());
	}

	@Test public void handlesNegativeValuesAndIntegerExtremes() {
		var bins = IntegerBarAggregation.aggregate(Map.of(Integer.MIN_VALUE, 2, Integer.MAX_VALUE, 3), 1);
		assertEquals(1, bins.size());
		assertEquals((long) Integer.MAX_VALUE + 1, bins.get(0).upperExclusive());
		assertEquals(5, bins.get(0).frequency(), 0);
		assertTrue(IntegerBarAggregation.aggregate(Map.of(-3, 1, 2, 1), 2).size() <= 2);
	}

	@Test public void rejectsInvalidFrequenciesAndAcceptsEmptyInput() {
		assertTrue(IntegerBarAggregation.aggregate(Map.of(), 10).isEmpty());
		assertThrows(IllegalArgumentException.class, () -> IntegerBarAggregation.aggregate(Map.of(1, -1), 10));
		assertThrows(IllegalArgumentException.class, () -> IntegerBarAggregation.aggregate(Map.of(1, Double.NaN), 10));
		assertThrows(IllegalArgumentException.class, () -> IntegerBarAggregation.aggregate(Map.of(1, 1), 0));
	}
}
