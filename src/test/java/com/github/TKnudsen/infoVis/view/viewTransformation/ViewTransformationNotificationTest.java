package com.github.TKnudsen.infoVis.view.viewTransformation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * <p>
 * Verifies embedding notifications observe invalidated state and allow listener
 * removal.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ViewTransformationNotificationTest {

	@Test
	public void listenersObserveNewMethodAndClearedColorsAndCanRemoveThemselves() {
		var transformation = new Fixture();
		transformation.colorLookup.put("item", Color.RED);
		List<String> events = new ArrayList<>();
		Runnable[] first = new Runnable[1];
		first[0] = () -> {
			assertEquals(ViewTransformation.DimRed.MDS, transformation.getDimRedMethod());
			assertTrue(transformation.colorLookup.isEmpty());
			assertNull(transformation.dimensionalityReductionPipeline);
			events.add("first");
			transformation.removeDimRedChangeListener(first[0]);
		};
		Runnable second = () -> events.add("second");
		transformation.addDimRedChangeListener(first[0]);
		transformation.addDimRedChangeListener(second);
		transformation.setDimRedMethod(ViewTransformation.DimRed.MDS);
		assertEquals(List.of("first", "second"), events);
		transformation.setDimRedMethod(ViewTransformation.DimRed.PCA);
		assertEquals(List.of("first", "second", "second"), events);
		transformation.removeDimRedChangeListener(second);
		transformation.setDimRedMethod(ViewTransformation.DimRed.MDS);
		assertEquals(3, events.size());
	}

	private static class Fixture extends ViewTransformation<String> {
		Fixture() {
			super(null, null);
		}
		public Color mapToColor(String key) {
			return Color.BLUE;
		}
		protected void refreshDimensionalityReductionPipeline() {
		}
	}

}
