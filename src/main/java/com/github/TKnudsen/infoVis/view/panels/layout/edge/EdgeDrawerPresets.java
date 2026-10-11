package com.github.TKnudsen.infoVis.view.panels.layout.edge;

/**
 * Named {@link CurvedArrowEdgeDrawer} configuration presets, for any consumer
 * that wants to offer a choice of edge style (e.g. a combobox) rather than
 * configuring a {@code CurvedArrowEdgeDrawer} by hand. Only one {@code
 * EdgeDrawer} implementation exists so far -- these presets cover the style
 * variations it already supports (straight vs. curved, with/without labels,
 * with/without an arrowhead) rather than needing separate classes per style.
 *
 * @version 1.0
 * @since 2026
 */
public final class EdgeDrawerPresets {

	public static final String STRAIGHT_ARROW = "Straight Arrow";
	public static final String CURVED_ARROW = "Curved Arrow";
	public static final String CURVED_ARROW_LABELS = "Curved Arrow + Labels";
	public static final String PLAIN_LINE = "Plain Line (no arrowhead)";

	public static final String[] NAMES = { STRAIGHT_ARROW, CURVED_ARROW, CURVED_ARROW_LABELS, PLAIN_LINE };

	public static <T> CurvedArrowEdgeDrawer<T> create(String name, double referenceSize) {
		CurvedArrowEdgeDrawer<T> drawer = new CurvedArrowEdgeDrawer<>();
		drawer.setReferenceSize(referenceSize);

		switch (name) {
		case CURVED_ARROW:
			drawer.setCurvature(0.05);
			break;
		case CURVED_ARROW_LABELS:
			drawer.setCurvature(0.05);
			drawer.setDrawLabels(true);
			break;
		case PLAIN_LINE:
			drawer.setCurvature(0);
			drawer.setArrowLengthRatio(0);
			break;
		case STRAIGHT_ARROW:
		default:
			drawer.setCurvature(0);
			break;
		}

		return drawer;
	}

	private EdgeDrawerPresets() {
	}
}
