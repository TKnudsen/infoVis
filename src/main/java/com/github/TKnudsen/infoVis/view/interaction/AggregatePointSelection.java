package com.github.TKnudsen.infoVis.view.interaction;

import java.awt.Point;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Maps hit-tested aggregate keys to their underlying entities for selection or
 * hover. Repeated hits on the same keys reuse an immutable, deduplicated list.
 * Invalidate the cache when aggregate membership changes.
 *
 * @param <K> aggregate key type
 * @param <T> underlying entity type
 * @version 1.0
 * @since 2026
 */
public final class AggregatePointSelection<K, T> implements IClickSelection<T> {
	private final IClickSelection<K> groups;
	private final Function<? super K, ? extends Collection<? extends T>> members;
	private List<K> previousKeys;
	private List<T> previousEntities = List.of();

	public AggregatePointSelection(IClickSelection<K> groups,
			Function<? super K, ? extends Collection<? extends T>> members) {
		this.groups = Objects.requireNonNull(groups);
		this.members = Objects.requireNonNull(members);
	}

	public void invalidate() { previousKeys = null; previousEntities = List.of(); }

	@Override public List<T> getElementsAtPoint(Point point) {
		List<K> hits = groups.getElementsAtPoint(point);
		List<K> keys = hits == null ? List.of() : List.copyOf(hits);
		if (keys.equals(previousKeys)) return previousEntities;
		LinkedHashSet<T> entities = new LinkedHashSet<>();
		for (K key : keys) {
			Collection<? extends T> items = members.apply(key);
			if (items != null) entities.addAll(items);
		}
		previousKeys = keys;
		previousEntities = List.copyOf(entities);
		return previousEntities;
	}
}
