package com.github.TKnudsen.infoVis.view.painters.dendrogram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Computes, externally (never mutating the caller's own node objects), the
 * per-node value, size-greedy rank, and aggregation-level frontier a
 * {@link DendrogramPainter} needs: always expand the largest remaining
 * candidate, the same cut strategy DMandML's
 * {@code DivisiveHierarchicalClustering}/{@code ClusterTree.cut(int)} use --
 * generalized here to work against any tree-shaped {@code T} via a
 * caller-supplied {@code Function<T, List<T>>} rather than one specific
 * clustering data model.
 *
 * @version 1.0
 * @since 2026
 */
public class DendrogramValues {

	private DendrogramValues() {
		// utility class
	}

	/**
	 * Bottom-up pass computing every node's value from {@code metric} into
	 * {@code values}. Must run before {@link #computeRanks} or
	 * {@link #cutFrontier}, both of which expand by value.
	 *
	 * @return {@code node}'s own value, same as {@code values.get(node)} after this call
	 */
	public static <T> double computeValues(T node, Function<T, List<T>> childrenFunction, DendrogramMetric<T> metric,
			Map<T, Double> values) {
		List<T> children = childrenFunction.apply(node);
		double value;

		if (children == null || children.isEmpty())
			value = metric.value(node);
		else {
			List<Double> childValues = new ArrayList<>(children.size());
			for (T child : children)
				childValues.add(computeValues(child, childrenFunction, metric, values));
			value = metric.aggregate(childValues);
		}

		values.put(node, value);
		return value;
	}

	/**
	 * Assigns every node a rank into {@code ranks}: 0 for the root, increasing
	 * in the order a greedy expansion (always the largest remaining candidate
	 * next) would reach it. {@link DendrogramLayout} uses this for vertical
	 * positioning; {@link #cutFrontier} uses the same expansion order but only
	 * up to {@code k} candidates.
	 */
	public static <T> void computeRanks(T root, Function<T, List<T>> childrenFunction, Map<T, Double> values,
			Map<T, Integer> ranks) {
		List<T> possibles = new ArrayList<>();
		possibles.add(root);
		int counter = 0;
		while (!possibles.isEmpty()) {
			int index = highestValueIndex(possibles, values);
			T n = possibles.remove(index);
			ranks.put(n, counter++);
			List<T> children = childrenFunction.apply(n);
			if (children != null)
				possibles.addAll(children);
		}
	}

	/**
	 * @return the current aggregation-level frontier: starting from the root,
	 *         repeatedly expand the highest-value splittable candidate until
	 *         there are at least {@code k} candidates or none are left to
	 *         expand (fewer than {@code k} leaves/candidates in the tree).
	 */
	public static <T> Set<T> cutFrontier(T root, Function<T, List<T>> childrenFunction, Map<T, Double> values,
			int k) {
		List<T> candidates = new ArrayList<>();
		candidates.add(root);

		while (candidates.size() < k) {
			int index = highestValueSplittableIndex(candidates, childrenFunction, values);
			if (index < 0)
				break;
			T expand = candidates.remove(index);
			candidates.addAll(childrenFunction.apply(expand));
		}

		Set<T> frontier = Collections.newSetFromMap(new IdentityHashMap<>());
		frontier.addAll(candidates);
		return frontier;
	}

	/** @return every node from the root down, stopping descent at {@code frontier} */
	public static <T> List<T> getVisibleNodes(T root, Function<T, List<T>> childrenFunction, Set<T> frontier) {
		List<T> nodes = new ArrayList<>();
		collectVisible(root, childrenFunction, frontier, nodes);
		return nodes;
	}

	private static <T> void collectVisible(T node, Function<T, List<T>> childrenFunction, Set<T> frontier,
			List<T> out) {
		if (frontier.contains(node))
			out.add(node);
		else {
			List<T> children = childrenFunction.apply(node);
			if (children != null)
				for (T child : children)
					collectVisible(child, childrenFunction, frontier, out);
		}
	}

	private static <T> int highestValueIndex(List<T> candidates, Map<T, Double> values) {
		int index = -1;
		double best = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < candidates.size(); i++) {
			double v = values.getOrDefault(candidates.get(i), 0.0);
			if (v > best) {
				best = v;
				index = i;
			}
		}
		return index;
	}

	private static <T> int highestValueSplittableIndex(List<T> candidates, Function<T, List<T>> childrenFunction,
			Map<T, Double> values) {
		int index = -1;
		double best = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < candidates.size(); i++) {
			T candidate = candidates.get(i);
			List<T> children = childrenFunction.apply(candidate);
			if (children == null || children.isEmpty())
				continue;
			double v = values.getOrDefault(candidate, 0.0);
			if (!Double.isFinite(v))
				continue;
			if (v > best) {
				best = v;
				index = i;
			}
		}
		return index;
	}
}
