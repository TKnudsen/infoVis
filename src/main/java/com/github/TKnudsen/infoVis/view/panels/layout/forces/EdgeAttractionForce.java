package com.github.TKnudsen.infoVis.view.panels.layout.forces;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import de.javagl.geom.Points;
import de.javagl.layoutanalyzer.AspectData;
import de.javagl.layoutanalyzer.aspects.AbstractAspect;
import de.javagl.layoutanalyzer.aspects.Aspect;
import de.javagl.layoutanalyzer.objects.LayoutObject;

/**
 * {@link Aspect} that pulls the SOURCE of each directed edge toward its
 * TARGET, proportional to the edge's weight and current distance (a plain
 * Hookean spring with no rest length -- always attracts, never pushes
 * apart). Deliberately one-sided ("asymmetric"): the target receives no
 * reaction force from that edge, unlike a normal spring-model edge force
 * (equal and opposite on both ends). For a directed, non-symmetric graph
 * (e.g. a motion-transition graph, where {@code a->b} and {@code b->a} may
 * have different weights, or only one direction may exist at all) this lets
 * the resting layout actually reflect which way the edges point, rather
 * than collapsing direction into a single undirected spring.
 *
 * <p>
 * {@code javagl}'s own {@link de.javagl.layoutanalyzer.aspects.PairwiseSpecificDistancesAttractionForce}
 * is the closest built-in equivalent, but it is symmetric, pulls toward a
 * fixed target distance rather than always attracting, and scans every
 * possible pair of {@link LayoutObject}s (its {@code pairwiseDistances} map
 * is expected to be dense). This class instead iterates only the sparse set
 * of edges actually given -- a real transition graph has far fewer edges
 * than node pairs, so a full {@code O(n^2)} scan would do mostly wasted
 * work.
 * </p>
 *
 * <p>
 * Without an opposing reaction on the target, the sum of forces this aspect
 * contributes across all nodes is generally nonzero, unlike every other
 * force in this package -- by itself, this could drift the whole layout's
 * center of mass over time. In practice this is kept in check by {@code
 * TargetPositionForce}, which continuously pulls every node back toward its
 * own externally supplied target position regardless of what this aspect
 * does; {@code javagl}'s own {@code Layouter} also recomputes velocity from
 * the current force fresh on every step (no carried-over momentum), so
 * there is no risk of oscillation building up from this asymmetry, only a
 * steady bias that the target-position force counteracts.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class EdgeAttractionForce extends AbstractAspect {

	private static final double EPSILON = 1e-8;

	/** {@code source -> (target -> edge weight)}; only positive-weight entries are meaningful. */
	private Map<LayoutObject, Map<LayoutObject, Double>> directedWeights;

	private double forceMagnifier = 1.0;

	public EdgeAttractionForce(Map<LayoutObject, Map<LayoutObject, Double>> directedWeights) {
		super("EdgeAttractionForce");
		this.directedWeights = Objects.requireNonNull(directedWeights);
	}

	/**
	 * Replaces the directed edge set this aspect pulls along -- e.g. the
	 * diagram's node or edge topology changed. Takes effect on the next layout
	 * step; safe to call from outside the layout thread, same as every other
	 * aspect's mutators in this package.
	 */
	public void setDirectedWeights(Map<LayoutObject, Map<LayoutObject, Double>> directedWeights) {
		this.directedWeights = Objects.requireNonNull(directedWeights);
	}

	public double getForceMagnifier() {
		return forceMagnifier;
	}

	public void setForceMagnifier(double forceMagnifier) {
		this.forceMagnifier = forceMagnifier;
	}

	@Override
	public AspectData computeLayoutData(List<? extends LayoutObject> layoutObjects) {
		Objects.requireNonNull(layoutObjects, "The layoutObjects are null");
		AspectData layoutData = new AspectData(Collections.unmodifiableList(new ArrayList<LayoutObject>(layoutObjects)),
				getWeight());

		for (Map.Entry<LayoutObject, Map<LayoutObject, Double>> row : directedWeights.entrySet()) {
			LayoutObject source = row.getKey();
			for (Map.Entry<LayoutObject, Double> cell : row.getValue().entrySet()) {
				LayoutObject target = cell.getKey();
				double weight = cell.getValue();
				if (source == target || weight <= 0)
					continue;

				computeForce(layoutData, source, target, weight);
			}
		}

		return layoutData;
	}

	private void computeForce(AspectData layoutData, LayoutObject source, LayoutObject target, double weight) {
		Point2D sourcePosition = source.getPosition();
		Point2D targetPosition = target.getPosition();
		double distance = sourcePosition.distance(targetPosition);
		if (distance <= EPSILON)
			return;

		double magnitude = weight * distance * forceMagnifier;
		Point2D direction = Points.sub(targetPosition, sourcePosition, null);
		Point2D force = layoutData.getForce(source);
		Points.addScaled(force, magnitude / distance, direction, force);
		layoutData.setForce(source, force);
	}
}
