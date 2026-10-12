package com.github.TKnudsen.infoVis.view.panels.layout;

/**
 * Static node-sizing math shared by {@link NodeLinkDiagram}'s own weighted
 * sizing ({@code setSizeWeightFunction}/{@code setSizeWeightScale}) and
 * whatever default node size a caller wants to derive from the available
 * canvas area and node count, rather than a single hand-picked constant.
 *
 * <p>
 * Ported from {@code relationDiscovery.view.panels.views.layout.
 * BinGraphLayoutUtility#calculateOptimalGlyphSize} (the {@code
 * relation-discovery} application's own bin-glyph sizing) -- the algorithm
 * itself has no {@code Bin}/domain dependency at all, so it moves here
 * unchanged rather than being reimplemented per application.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class NodeSizing {

	private static final double MIN_GLYPH_SIZE = 20.0;
	private static final double MAX_GLYPH_SIZE = 150.0;
	private static final double ASPECT_RATIO = 1.33; // width/height ratio
	private static final double SPACING_FACTOR = 1.5; // extra space between glyphs

	private NodeSizing() {
	}

	/**
	 * Packs {@code nodeCount} nodes into {@code panelWidth} x {@code
	 * panelHeight}: area per node, divided by a spacing factor for visual
	 * separation, turned into width/height at a fixed aspect ratio, clamped to
	 * [{@value #MIN_GLYPH_SIZE}, {@value #MAX_GLYPH_SIZE}], then scaled.
	 *
	 * @param scale user-specified scale factor (1.0 = unscaled)
	 * @return {@code [width, height]} of the resulting node size
	 */
	public static double[] calculateOptimalGlyphSize(double panelWidth, double panelHeight, int nodeCount,
			double scale) {
		if (nodeCount <= 0)
			return new double[] { MIN_GLYPH_SIZE, MIN_GLYPH_SIZE };

		double totalArea = panelWidth * panelHeight;
		double areaPerNode = totalArea / nodeCount;
		double spacedArea = areaPerNode / (SPACING_FACTOR * SPACING_FACTOR);

		double sqrt = Math.sqrt(spacedArea);
		double width = Math.max(MIN_GLYPH_SIZE, Math.min(MAX_GLYPH_SIZE, sqrt));
		double height = width / ASPECT_RATIO;

		width *= scale;
		height *= scale;

		return new double[] { width, height };
	}
}
