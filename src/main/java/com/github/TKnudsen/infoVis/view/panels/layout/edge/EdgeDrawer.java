package com.github.TKnudsen.infoVis.view.panels.layout.edge;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.panels.layout.NodeLinkDiagram;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationTheme;

/**
 * Pluggable edge-rendering strategy for {@link NodeLinkDiagram}, the same
 * injected-strategy shape the diagram already uses for node positions and
 * painters. Lets a consumer swap in a different visual treatment (or layer
 * a second kind of edge, e.g. {@code relation-discovery}'s bin-to-bin edges
 * vs. its separate cluster-centroid edges) without subclassing the diagram
 * itself.
 *
 * @param <T> the node type
 * @version 1.0
 * @since 2026
 */
public interface EdgeDrawer<T> {

	/**
	 * @param from     the edge's source node
	 * @param fromRect the source node's current on-screen rectangle
	 * @param to       the edge's target node
	 * @param toRect   the target node's current on-screen rectangle
	 * @param weight   in [0,1]
	 */
	void draw(Graphics2D g2, T from, Rectangle2D fromRect, T to, Rectangle2D toRect, double weight,
			VisualizationTheme theme);
}
