package com.github.TKnudsen.infoVis.view.panels.dendrogram;

import java.awt.BorderLayout;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.JCheckBox;
import javax.swing.JPanel;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramMetric;

import de.javagl.selection.LoggingSelectionListener;

/**
 * <p>
 * DendrogramPanelTester
 *
 * Builds a small synthetic divisive hierarchy (recursively bisects a cloud
 * of random 2D points by farthest-pair distance, the same splitting idea
 * {@code MaximumDistanceSplitting} uses in DMandML's real
 * {@code DivisiveHierarchicalClustering}) as instances of this tester's own
 * tiny {@link SyntheticClusterNode} class -- deliberately NOT a type
 * {@code DendrogramPanel} provides, to demonstrate that it renders any
 * tree-shaped object a caller already has, via a plain children-accessor
 * function, with no DMandML dependency and no dedicated node type to adapt
 * into first.
 *
 * <p>
 * Shows the same tree in two side-by-side {@link DendrogramPanel}s, cut at
 * different aggregation levels, sharing one selection/highlight/filter model
 * triple between them -- selecting, hovering or right-click-filtering a node
 * in either panel is reflected in the other, to demonstrate the linking
 * {@link DendrogramPanel#getSelectionModel()}'s own Javadoc describes.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class DendrogramPanelTester {

	// ============================================================
	// PARAMETERS (play around here)
	// ============================================================

	private static final int POINT_COUNT = 400;
	private static final int MIN_CLUSTER_SIZE = 4;
	private static final int INITIAL_AGGREGATION_LEVEL = 6;
	private static final int MAX_NODES_TO_DRAW = 60;

	private static final long RANDOM_SEED = 42;

	// ============================================================
	// MAIN
	// ============================================================

	public static void main(String[] args) {
		Random random = new Random(RANDOM_SEED);

		List<double[]> points = syntheticPointCloud(random);
		SyntheticClusterNode root = buildDivisiveHierarchy(points);

		DendrogramMetric<SyntheticClusterNode> metric = new DendrogramMetric<SyntheticClusterNode>() {
			@Override
			public double value(SyntheticClusterNode leaf) {
				return leaf.points.size();
			}

			@Override
			public double aggregate(List<Double> childValues) {
				double sum = 0;
				for (double v : childValues)
					sum += v;
				return sum;
			}
		};

		// DendrogramPanels.createLinked builds the shared selection/highlight/filter
		// model triple itself -- selecting, hovering or filtering in one panel is
		// reflected in the other, since both read/write the same instances (see
		// DendrogramPanel's class Javadoc)
		List<DendrogramPanel<SyntheticClusterNode>> linked = DendrogramPanels.createLinked(root, n -> n.children,
				metric, 2);
		DendrogramPanel<SyntheticClusterNode> left = linked.get(0);
		DendrogramPanel<SyntheticClusterNode> right = linked.get(1);

		left.addSelectionListener(new LoggingSelectionListener<>());

		left.setAggregationLevel(INITIAL_AGGREGATION_LEVEL);
		left.getDendrogramPainter().setMaxNodesToDraw(MAX_NODES_TO_DRAW);
		left.setFillColorFunction(DendrogramPanelTester::colorByCentroid);
		left.setOnNodeClicked(
				node -> System.out.println("DendrogramPanelTester: clicked node, " + node.points.size() + " points"));

		// a different cut of the very same tree, not an independent copy -- that's
		// the point: two different "views" onto one shared state
		right.setAggregationLevel(INITIAL_AGGREGATION_LEVEL * 2);
		right.getDendrogramPainter().setMaxNodesToDraw(MAX_NODES_TO_DRAW);
		right.setFillColorFunction(DendrogramPanelTester::colorByCentroid);

		JCheckBox showChildNodeIndicatorsCheckBox = new JCheckBox("Show child node indicators",
				left.isShowChildNodeIndicators());
		showChildNodeIndicatorsCheckBox.addActionListener(e -> {
			left.setShowChildNodeIndicators(showChildNodeIndicatorsCheckBox.isSelected());
			right.setShowChildNodeIndicators(showChildNodeIndicatorsCheckBox.isSelected());
		});

		JCheckBox showParentNodeIndicatorsCheckBox = new JCheckBox("Show parent node indicators",
				left.isShowParentNodeIndicators());
		showParentNodeIndicatorsCheckBox.addActionListener(e -> {
			left.setShowParentNodeIndicators(showParentNodeIndicatorsCheckBox.isSelected());
			right.setShowParentNodeIndicators(showParentNodeIndicatorsCheckBox.isSelected());
		});

		JPanel toolbar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));
		toolbar.add(showChildNodeIndicatorsCheckBox);
		toolbar.add(showParentNodeIndicatorsCheckBox);

		JPanel dendrogramsRow = new JPanel(new java.awt.GridLayout(1, 2, 8, 0));
		dendrogramsRow.add(left);
		dendrogramsRow.add(right);

		JPanel container = new JPanel(new BorderLayout());
		container.add(toolbar, BorderLayout.NORTH);
		container.add(dendrogramsRow, BorderLayout.CENTER);

		SVGFrameTools.dropSVGFrame(container,
				"DendrogramPanelTester -- two linked dendrograms (shared selection/highlight/filter)", 1400, 630);

		System.out.println("Two views of the same tree, sharing selection/highlight/filter: select, hover, or"
				+ " right-click-filter a node in either panel and watch it reflected in the other.");
		System.out.println("Left: aggregation level " + INITIAL_AGGREGATION_LEVEL + ". Right: "
				+ (INITIAL_AGGREGATION_LEVEL * 2) + " (a deeper cut of the same tree).");
		System.out.println("Per panel: drag the dashed cut line (cursor changes near it) to change its own"
				+ " aggregation level; scroll the mouse wheel over it to zoom (lay out more or fewer ranks);"
				+ " right-click (no drag) a node to toggle its filter status; right-click-drag to lasso-select.");
	}

	// ============================================================
	// BUILDING BLOCKS
	// ============================================================

	/**
	 * A plain tree node, with no base class or interface -- {@code
	 * DendrogramPanel} needs nothing more than the {@code children -> List<N>}
	 * function passed to its constructor above.
	 */
	private static class SyntheticClusterNode {
		/**
		 * Every point in this node's whole subtree, on leaves and internal nodes
		 * alike -- unlike {@link DendrogramMetric#value}, which only ever reads a
		 * leaf's own value, a fill-color function is called on every drawn node
		 * (frontier, ancestor and child-indicator alike), so an internal node
		 * needs its own representative points too, for {@link #colorByCentroid}.
		 */
		final List<double[]> points;
		final List<SyntheticClusterNode> children;

		SyntheticClusterNode(List<double[]> points, List<SyntheticClusterNode> children) {
			this.points = points;
			this.children = children;
		}
	}

	private static List<double[]> syntheticPointCloud(Random random) {
		List<double[]> points = new ArrayList<>(POINT_COUNT);
		// a handful of Gaussian blobs, so the recursive split actually finds
		// natural cluster structure instead of just chopping uniform noise
		int blobCount = 5 + random.nextInt(4);
		for (int b = 0; b < blobCount; b++) {
			double cx = random.nextDouble() * 100;
			double cy = random.nextDouble() * 100;
			int blobSize = POINT_COUNT / blobCount;
			for (int i = 0; i < blobSize; i++)
				points.add(new double[] { cx + random.nextGaussian() * 6, cy + random.nextGaussian() * 6 });
		}
		return points;
	}

	/**
	 * Recursively bisects {@code points} by farthest-pair distance (the same
	 * idea {@code MaximumDistanceSplitting} uses): find the two points farthest
	 * apart, assign everything else to whichever of the two it's closer to,
	 * recurse into both halves until a side drops below
	 * {@link #MIN_CLUSTER_SIZE}, at which point it becomes a leaf holding
	 * whatever points it has left.
	 */
	private static SyntheticClusterNode buildDivisiveHierarchy(List<double[]> points) {
		if (points.size() < MIN_CLUSTER_SIZE)
			return new SyntheticClusterNode(points, List.of());

		double[][] farthestPair = farthestPair(points);
		List<double[]> left = new ArrayList<>();
		List<double[]> right = new ArrayList<>();
		for (double[] p : points)
			(distance(p, farthestPair[0]) <= distance(p, farthestPair[1]) ? left : right).add(p);

		if (left.size() < MIN_CLUSTER_SIZE || right.size() < MIN_CLUSTER_SIZE)
			return new SyntheticClusterNode(points, List.of());

		return new SyntheticClusterNode(points, List.of(buildDivisiveHierarchy(left), buildDivisiveHierarchy(right)));
	}

	private static double[][] farthestPair(List<double[]> points) {
		double[] a = points.get(0);
		double[] b = points.get(0);
		double best = -1;
		// O(n^2), fine for a tester at a few hundred points
		for (double[] p : points)
			for (double[] q : points) {
				double d = distance(p, q);
				if (d > best) {
					best = d;
					a = p;
					b = q;
				}
			}
		return new double[][] { a, b };
	}

	private static double distance(double[] p, double[] q) {
		return Math.hypot(p[0] - q[0], p[1] - q[1]);
	}

	/**
	 * Full-hue-range color from a node's centroid direction relative to the
	 * point cloud's center -- diverse and stable across level changes (a
	 * node's centroid barely shifts as its subtree splits/merges), unlike an
	 * earlier version of this tester that colored purely by size (a narrow,
	 * same-hue-family gradient that didn't demonstrate the color hook well).
	 */
	private static Color colorByCentroid(SyntheticClusterNode node) {
		double cx = 0, cy = 0;
		for (double[] p : node.points) {
			cx += p[0];
			cy += p[1];
		}
		cx /= node.points.size();
		cy /= node.points.size();

		double angle = Math.atan2(cy - 50, cx - 50);
		float hue = (float) ((angle + Math.PI) / (2 * Math.PI));
		return Color.getHSBColor(hue, 0.65f, 0.85f);
	}
}
