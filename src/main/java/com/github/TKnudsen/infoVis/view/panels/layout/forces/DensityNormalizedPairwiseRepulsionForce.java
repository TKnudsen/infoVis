package com.github.TKnudsen.infoVis.view.panels.layout.forces;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import de.javagl.geom.Points;
import de.javagl.layoutanalyzer.AspectData;
import de.javagl.layoutanalyzer.aspects.AbstractAspect;
import de.javagl.layoutanalyzer.aspects.Aspect;
import de.javagl.layoutanalyzer.aspects.PairwiseRepulsionForce;
import de.javagl.layoutanalyzer.objects.LayoutObject;

/**
 * {@link Aspect} that repels nearby {@link LayoutObject}s from each other,
 * the same way javagl's own {@link PairwiseRepulsionForce} does, but with
 * each node's accumulated repulsion divided by how many neighbors it
 * currently has within {@link #setRepulsionDistance(double) repulsionDistance}.
 *
 * <p>
 * Without that normalization, a node's total force is the raw sum of its
 * pairwise contributions, so it scales directly with local node density --
 * fine for a sparse graph (a dozen nodes, at most a few neighbors each), but
 * with hundreds or thousands of nodes positioned close together (e.g. by a
 * dimensionality-reduction projection), a single node can have dozens of
 * neighbors within range simultaneously, producing force magnitudes far
 * beyond anything a sparse graph would ever see at the same weight setting.
 * Dividing by neighbor count keeps a node's net force roughly comparable
 * regardless of how dense its neighborhood happens to be.
 * </p>
 *
 * <p>
 * Neighbor counts are a deliberate pre-process ({@link
 * #precomputeNeighborDensity(List)}), not recomputed every physics step:
 * call it once after construction and again whenever the node set or
 * positions change meaningfully (e.g. after new target positions are
 * assigned), rather than paying its own O(n^2) cost on every single step on
 * top of the per-step force computation's own O(n^2) cost.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class DensityNormalizedPairwiseRepulsionForce extends AbstractAspect implements Aspect {

	private static final double EPSILON = 1e-8;

	private final Point2D difference = new Point2D.Double();
	private final Point2D direction = new Point2D.Double();

	private double repulsionDistance;
	private final Object lock = new Object();
	private final Map<LayoutObject, Integer> neighborCounts = new IdentityHashMap<>();

	public DensityNormalizedPairwiseRepulsionForce(double repulsionDistance) {
		super("PairwiseRepulsionForce");
		setRepulsionDistance(repulsionDistance);
	}

	public void setRepulsionDistance(double repulsionDistance) {
		this.repulsionDistance = repulsionDistance;
	}

	public double getRepulsionDistance() {
		return repulsionDistance;
	}

	/**
	 * Recomputes, for every node, how many others currently sit within {@link
	 * #getRepulsionDistance()} -- an O(n^2) pass done once per call. See the
	 * class Javadoc for why this is a separate, caller-triggered pre-process
	 * rather than something recomputed inside every {@link #computeLayoutData}.
	 */
	public void precomputeNeighborDensity(List<? extends LayoutObject> layoutObjects) {
		// built up fully in a local map first, published under the lock in one
		// step -- computeForce() (on the background layout thread, see the class
		// Javadoc) reads neighborCounts under the same lock; without it, a
		// concurrent clear()+repopulate racing against those reads (e.g.
		// triggered by addNode()/removeNode() on the EDT while the physics
		// thread is mid-step) corrupts IdentityHashMap's internal state badly
		// enough that even a getOrDefault(key, nonNullDefault) call can return
		// null
		Map<LayoutObject, Integer> counts = new IdentityHashMap<>();
		for (LayoutObject layoutObject : layoutObjects)
			counts.put(layoutObject, 0);

		for (int i = 0; i < layoutObjects.size(); i++) {
			LayoutObject a = layoutObjects.get(i);
			for (int j = i + 1; j < layoutObjects.size(); j++) {
				LayoutObject b = layoutObjects.get(j);
				if (a.getPosition().distance(b.getPosition()) < repulsionDistance) {
					counts.merge(a, 1, Integer::sum);
					counts.merge(b, 1, Integer::sum);
				}
			}
		}

		synchronized (lock) {
			neighborCounts.clear();
			neighborCounts.putAll(counts);
		}
	}

	@Override
	public AspectData computeLayoutData(List<? extends LayoutObject> layoutObjects) {
		Objects.requireNonNull(layoutObjects, "The layoutObjects are null");

		AspectData layoutData = new AspectData(Collections.unmodifiableList(new ArrayList<>(layoutObjects)),
				getWeight());
		for (int i = 0; i < layoutObjects.size(); i++)
			for (int j = i + 1; j < layoutObjects.size(); j++)
				computeForce(layoutData, layoutObjects.get(i), layoutObjects.get(j));

		return layoutData;
	}

	private void computeForce(AspectData layoutData, LayoutObject a, LayoutObject b) {
		Point2D positionA = a.getPosition();
		Point2D positionB = b.getPosition();
		double distance = positionA.distance(positionB);
		if (distance >= repulsionDistance)
			return;

		if (distance < EPSILON) {
			positionB.setLocation(positionA.getX() + 1, positionA.getY());
			difference.setLocation(1.0, 0.0);
			direction.setLocation(1.0, 0.0);
			distance = 1.0;
		} else {
			Points.sub(positionB, positionA, difference);
			Points.scale(difference, 1.0 / distance, direction);
		}

		Point2D forceA = layoutData.getForce(a);
		Point2D forceB = layoutData.getForce(b);
		double factor = (repulsionDistance - distance) * 0.5;

		int countA;
		int countB;
		synchronized (lock) {
			countA = neighborCounts.getOrDefault(a, 1);
			countB = neighborCounts.getOrDefault(b, 1);
		}
		double normA = Math.max(1, countA);
		double normB = Math.max(1, countB);

		Points.addScaled(forceA, -factor / normA, direction, forceA);
		Points.addScaled(forceB, factor / normB, direction, forceB);
		layoutData.setForce(a, forceA);
		layoutData.setForce(b, forceB);
	}
}
