package com.github.TKnudsen.infoVis.view.painters.treemap;

import java.awt.Color;

/**
 * Neutral gray ramp for hierarchy depth. Shallower levels are darker and deeper
 * levels lighter, bounded between gray 40 and 232. Depths beyond 16 share the final shade.
 * Keep the same maximum depth when navigating so depth colors remain stable.
 *
 * @version 1.01
 * @since 2026
 */
public final class TreemapDepthColors {

	public static final int MAXIMUM_DEPTH = 16;
	private final Color[] colors;
	private final boolean capped;

	/** @param maximumDepth deepest level represented by the palette, including level zero */
	public TreemapDepthColors(int maximumDepth) {
		if (maximumDepth < 0) throw new IllegalArgumentException("Maximum depth must be non-negative");
		capped = maximumDepth > MAXIMUM_DEPTH;
		int shownDepth = Math.min(maximumDepth, MAXIMUM_DEPTH);
		colors = new Color[shownDepth + 1];
		for (int depth = 0; depth < colors.length; depth++) {
			int gray = shownDepth == 0 ? 136 : 40 + (int) Math.round(192.0 * depth / shownDepth);
			colors[depth] = new Color(gray, gray, gray);
		}
	}

	public int getMaximumDepth() { return colors.length - 1; }

	/** @return depth label; the last level includes a plus sign when deeper levels are grouped */
	public String getDepthLabel(int depth) {
		if (depth < 0) throw new IllegalArgumentException("Depth must be non-negative");
		int band = Math.min(depth, getMaximumDepth());
		return Integer.toString(band) + (capped && band == getMaximumDepth() ? "+" : "");
	}

	/** @return gray for this level; depths above the maximum use its final shade */
	public Color getColor(int depth) {
		if (depth < 0) throw new IllegalArgumentException("Depth must be non-negative");
		return colors[Math.min(depth, getMaximumDepth())];
	}
}
