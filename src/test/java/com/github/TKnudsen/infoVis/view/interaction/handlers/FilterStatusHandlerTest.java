package com.github.TKnudsen.infoVis.view.interaction.handlers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.interaction.event.FilterChangedEvent;
import com.github.TKnudsen.infoVis.view.interaction.event.FilterStatusListener;

/**
 * <p>
 * Verifies live filter composition, registration and change notification contracts.
 * </p>
 *
 * @version 1.00
 * @since 2026-12-06
 */
public class FilterStatusHandlerTest {

	@Test
	public void evaluatesLivePredicatesWithShortCircuitAnd() {
		FilterStatusHandler<Integer> handler = new FilterStatusHandler<>();
		assertTrue(handler.test(1));
		AtomicInteger minimum = new AtomicInteger(3);
		AtomicInteger calls = new AtomicInteger();
		handler.addFilter(value -> value >= minimum.get());
		handler.addFilter(value -> {
			calls.incrementAndGet();
			return value % 2 == 0;
		});
		assertFalse(handler.test(2));
		assertEquals(0, calls.get());
		assertFalse(handler.test(3));
		assertTrue(handler.test(4));
		minimum.set(1);
		assertTrue(handler.test(2));
	}

	@Test(expected = NullPointerException.class)
	public void rejectsNullPredicateAtRegistration() {
		new FilterStatusHandler<Integer>().addFilter(null);
	}

	@Test(expected = NullPointerException.class)
	public void rejectsNullListenerAtRegistration() {
		new FilterStatusHandler<Integer>().addFilterStatusListener(null);
	}

	@Test
	public void removalOnlyNotifiesWhenRegisteredFilterWasRemoved() {
		FilterStatusHandler<Integer> handler = new FilterStatusHandler<>();
		AtomicInteger events = new AtomicInteger();
		handler.addFilterStatusListener(event -> events.incrementAndGet());
		Predicate<Integer> reject = value -> false;
		handler.removeFilter(reject);
		handler.removeFilter(null);
		assertEquals(0, events.get());
		handler.addFilter(reject);
		assertFalse(handler.test(1));
		handler.removeFilter(reject);
		assertTrue(handler.test(1));
		handler.removeFilter(reject);
		assertEquals(2, events.get());
	}

	@Test
	public void reRegistrationStillRefreshesAndMovesPredicateToEndWithoutDuplicates() {
		FilterStatusHandler<Integer> handler = new FilterStatusHandler<>();
		List<String> evaluations = new ArrayList<>();
		AtomicInteger events = new AtomicInteger();
		handler.addFilterStatusListener(event -> events.incrementAndGet());
		Predicate<Integer> first = value -> {
			evaluations.add("first");
			return true;
		};
		handler.addFilter(first);
		handler.addFilter(value -> {
			evaluations.add("second");
			return true;
		});
		handler.addFilter(first);
		assertEquals(3, events.get());
		assertTrue(handler.test(1));
		assertEquals(List.of("second", "first"), evaluations);
	}

	@Test
	public void routesOnlyRegisteredFilterEventsAndPreservesExplicitRefresh() {
		FilterStatusHandler<Integer> handler = new FilterStatusHandler<>();
		Predicate<Integer> positive = value -> value > 0;
		handler.addFilter(positive);
		List<FilterChangedEvent<Integer>> events = new ArrayList<>();
		handler.addFilterStatusListener(events::add);
		handler.filterStatusChanged(null);
		handler.filterStatusChanged(new FilterChangedEvent<>(this, value -> false));
		assertTrue(events.isEmpty());
		handler.filterStatusChanged(new FilterChangedEvent<>(this, positive));
		handler.notifyFilterStatusChanged();
		assertEquals(2, events.size());
		for (FilterChangedEvent<Integer> event : events) {
			assertSame(handler, event.getSource());
			assertSame(handler, event.getFilterStatus());
			assertFalse(event.getFilterStatus().test(-1));
		}
		handler.removeFilter(positive);
		events.clear();
		handler.filterStatusChanged(new FilterChangedEvent<>(this, positive));
		assertTrue(events.isEmpty());
	}

	@Test
	public void listenersCanRemoveThemselvesDuringNotificationAndAreNotDuplicated() {
		FilterStatusHandler<Integer> handler = new FilterStatusHandler<>();
		List<String> calls = new ArrayList<>();
		FilterStatusListener<Integer> once = new FilterStatusListener<Integer>() {
			@Override
			public void filterStatusChanged(FilterChangedEvent<Integer> event) {
				calls.add("once");
				handler.removeFilterStatusListener(this);
			}
		};
		handler.addFilterStatusListener(once);
		handler.addFilterStatusListener(once);
		handler.addFilterStatusListener(event -> calls.add("persistent"));
		handler.notifyFilterStatusChanged();
		handler.notifyFilterStatusChanged();
		assertEquals(List.of("once", "persistent", "persistent"), calls);
	}
}
