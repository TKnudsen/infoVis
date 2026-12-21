package com.github.TKnudsen.infoVis.view.painters.parallelCoordinates;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * <p>
 * Verifies density-dependent stroke widths without changing small datasets.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ParallelCoordinatesDensityTest {

	@Test
	public void denseDatasetsThinStrokesWithAOnePixelFloor() {
		float base = ParallelCoordinatesPainter.calculatePointSize(2000, 2000);
		assertEquals(base, ParallelCoordinatesPainter.calculatePointSize(2000, 2000, 100), 0);
		assertEquals(base / 2, ParallelCoordinatesPainter.calculatePointSize(2000, 2000, 1000), 1e-6);
		assertEquals(base / 4, ParallelCoordinatesPainter.calculatePointSize(2000, 2000, 10000), 1e-6);
		assertEquals(1, ParallelCoordinatesPainter.calculatePointSize(100, 100, 1000000), 0);
	}

}
