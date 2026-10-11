package com.github.TKnudsen.infoVis.va.aggregates;

import java.util.List;

/**
 * One node of a domain-agnostic hierarchy of {@link VisualAggregate}s (e.g.
 * a hierarchical-clustering dendrogram's tree) -- see {@link
 * VisualAggregate}'s Javadoc for why this exists and where it is headed.
 *
 * @param <T> the raw item type the wrapped {@link VisualAggregate}s group
 * @version 1.0
 * @since 2026
 */
public interface VisualAggregateNode<T> {

	VisualAggregate<T> getAggregate();

	List<VisualAggregateNode<T>> getChildren();

	default boolean isLeaf() {
		List<VisualAggregateNode<T>> children = getChildren();
		return children == null || children.isEmpty();
	}
}
