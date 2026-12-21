package com.github.TKnudsen.infoVis.view.interaction.handlers;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import com.github.TKnudsen.infoVis.view.interaction.event.FilterChangedEvent;
import com.github.TKnudsen.infoVis.view.interaction.event.FilterStatusListener;

/**
 * <p>
 * Combines live filter predicates using AND and broadcasts changes to registered
 * listeners. Mutable filters must route their change events to this handler or
 * explicitly request a refresh.
 * </p>
 *
 * @version 1.05
 * @since 2018
 */
public class FilterStatusHandler<T> implements FilterStatusListener<T>, Predicate<T> {

	private final List<Predicate<T>> filters = new ArrayList<>();

	private final List<FilterStatusListener<T>> filterStatusListeners = new ArrayList<FilterStatusListener<T>>();

	/**
	 * Registers a predicate and broadcasts the combined status. Re-registering an
	 * existing predicate moves it to the end of the evaluation order and also
	 * broadcasts, allowing callers to refresh mutable criteria.
	 * 
	 * @param predicate predicate; must not be null
	 * @throws NullPointerException if the predicate is null
	 */
	public void addFilter(Predicate<T> predicate) {
		Objects.requireNonNull(predicate, "predicate");
		this.filters.remove(predicate);

		this.filters.add(predicate);

		handleFilterStatusChange();
	}

	public void removeFilter(Predicate<T> predicate) {
		if (this.filters.remove(predicate))
			handleFilterStatusChange();
	}

	/**
	 * Registers a listener once, moving it to the end on re-registration.
	 *
	 * @param listener listener; must not be null
	 * @throws NullPointerException if the listener is null
	 */
	public void addFilterStatusListener(FilterStatusListener<T> listener) {
		Objects.requireNonNull(listener, "listener");
		this.filterStatusListeners.remove(listener);

		this.filterStatusListeners.add(listener);
	}

	public void removeFilterStatusListener(FilterStatusListener<T> listener) {
		this.filterStatusListeners.remove(listener);
	}

	@Override
	public void filterStatusChanged(FilterChangedEvent<T> filterChangedEvent) {
		if (filterChangedEvent == null)
			return;

		Predicate<T> predicate = filterChangedEvent.getFilterStatus();
		if (filters.contains(predicate))
			handleFilterStatusChange();
	}

	/**
	 * Forces a re-broadcast of the current combined filter status, without
	 * changing which predicates are registered -- useful when a registered
	 * predicate's own evaluation criteria changed in place (e.g. a slider
	 * moved) without going through {@link #addFilter(Predicate)}.
	 */
	public void notifyFilterStatusChanged() {
		handleFilterStatusChange();
	}

	private void handleFilterStatusChange() {
		FilterChangedEvent<T> filterChangedEvent = new FilterChangedEvent<>(this, this);

		// snapshot: a listener may add/remove listeners in response to this event
		for (FilterStatusListener<T> filterStatusListener : new ArrayList<>(filterStatusListeners))
			filterStatusListener.filterStatusChanged(filterChangedEvent);
	}

	@Override
	public boolean test(T t) {
		for (Predicate<T> p : filters)
			if (!p.test(t))
				return false;
		return true;
	}

}
