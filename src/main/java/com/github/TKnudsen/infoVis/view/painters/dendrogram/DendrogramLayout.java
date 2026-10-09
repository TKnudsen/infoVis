package com.github.TKnudsen.infoVis.view.painters.dendrogram;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Lays a tree out left-to-right by rank into an external {@code positions}
 * map, generic over any tree-shaped {@code T}: a node's X splits its
 * parent's horizontal span proportionally to each child's value, and its Y
 * comes from its rank (see {@link DendrogramValues#computeRanks}) via a
 * curve that spaces out low ranks (the few, large, currently-interesting
 * clusters) more than high ones. Requires {@link DendrogramValues#computeValues}
 * and {@link DendrogramValues#computeRanks} to have already run.
 *
 * @version 1.0
 * @since 2026
 */
public class DendrogramLayout {

	private DendrogramLayout() {
		// utility class
	}

	/**
	 * @param root           the tree's root
	 * @param childrenFunction a node's children, or an empty/null list for a leaf
	 * @param values         every node's value, from {@link DendrogramValues#computeValues}
	 * @param ranks          every node's rank, from {@link DendrogramValues#computeRanks}
	 * @param rectangle      the area to lay the tree out into
	 * @param maxNodesToDraw ranks at or above this are not laid out at all (an
	 *                       unbounded tree would otherwise lay out every leaf);
	 *                       also controls how spread-out the low ranks are --
	 *                       see {@link #relativeY(int, int)}
	 * @param positions      filled in with each laid-out node's position
	 */
	public static <T> void layout(T root, Function<T, List<T>> childrenFunction, Map<T, Double> values,
			Map<T, Integer> ranks, Rectangle2D rectangle, int maxNodesToDraw, Map<T, Point2D.Float> positions) {
		if (root == null || rectangle == null)
			return;

		layoutNode(root, childrenFunction, values, ranks, rectangle.getX(), rectangle.getWidth(), rectangle,
				maxNodesToDraw, positions);
	}

	private static <T> void layoutNode(T node, Function<T, List<T>> childrenFunction, Map<T, Double> values,
			Map<T, Integer> ranks, double offset, double space, Rectangle2D rectangle, int maxNodesToDraw,
			Map<T, Point2D.Float> positions) {
		int rank = ranks.getOrDefault(node, 0);
		double y = rectangle.getY() + relativeY(rank, maxNodesToDraw) * rectangle.getHeight();
		positions.put(node, new Point2D.Float((float) (offset + space / 2), (float) y));

		if (rank >= maxNodesToDraw)
			return;

		List<T> children = childrenFunction.apply(node);
		if (children == null || children.isEmpty())
			return;

		double totalValue = 0;
		for (T child : children)
			totalValue += Math.max(0, values.getOrDefault(child, 0.0));

		double childOffset = offset;
		for (T child : children) {
			double share = totalValue > 0 ? Math.max(0, values.getOrDefault(child, 0.0)) / totalValue
					: 1.0 / children.size();
			double childSpace = space * share;
			layoutNode(child, childrenFunction, values, ranks, childOffset, childSpace, rectangle, maxNodesToDraw,
					positions);
			childOffset += childSpace;
		}
	}

	/**
	 * The Y pixel the layout curve assigns a given rank, independent of any
	 * actual node -- used to position the aggregation-level cut line at the
	 * rank boundary itself rather than at a particular frontier member's
	 * position (a frontier can legitimately include an early, unsplittable
	 * leaf whose own rank -- and so Y -- is far higher than the level number
	 * would suggest, which must not drag the line down to it).
	 */
	public static double yForRank(int rank, int maxNodesToDraw, Rectangle2D rectangle) {
		return rectangle.getY() + relativeY(rank, maxNodesToDraw) * rectangle.getHeight();
	}

	/**
	 * A small constant offset at the top, then ranks spaced out by an
	 * inverse-quadratic falloff so the first few (largest, most relevant)
	 * clusters get noticeably more vertical room than later ones, converging
	 * to the bottom edge once {@code rank} reaches {@code maxNodesToDraw}.
	 */
	private static double relativeY(int rank, int maxNodesToDraw) {
		double yOffset = 0.2 * Math.min(1.0, 1 / Math.sqrt(Math.max(1, maxNodesToDraw)));
		double rest = 1.0 - yOffset;

		if (rank == 0 && maxNodesToDraw < 2)
			return yOffset;
		if (rank >= maxNodesToDraw)
			return 1.0;

		double max = maxNodesToDraw * (maxNodesToDraw - 1) / 2.0;
		double d = maxNodesToDraw - rank;
		d = d * (d - 1) / 2.0;

		max = max * max;
		d = d * d;

		return yOffset + rest * (1 - (d / max));
	}
}
