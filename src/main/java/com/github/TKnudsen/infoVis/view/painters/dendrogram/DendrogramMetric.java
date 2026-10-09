package com.github.TKnudsen.infoVis.view.painters.dendrogram;

import java.util.List;

/**
 * Supplies the per-node "size" {@link DendrogramValues} computes and
 * {@link DendrogramLayout}/the aggregation-level cut use to decide expansion
 * order and node radius.
 *
 * <p>
 * Unlike {@code TreemapMetric} (which inspects a {@code TreemapNode}'s
 * wrapped item), this is evaluated directly against the caller's own node
 * type {@code T} -- {@link DendrogramPainter} has no node type of its own to
 * wrap it in; it renders whatever tree-shaped object the caller already has
 * (e.g. DMandML's {@code ClusterTreeNode}), identified via a
 * {@code Function<T, List<T>>} rather than a dedicated node class.
 *
 * @param <T> the caller's own node type
 * @version 1.0
 * @since 2026
 */
public interface DendrogramMetric<T> {

	/** @return a leaf's own value, e.g. a cluster's element count */
	double value(T leaf);

	/** @return an internal node's value, aggregated from its already-computed children */
	double aggregate(List<Double> childValues);
}
