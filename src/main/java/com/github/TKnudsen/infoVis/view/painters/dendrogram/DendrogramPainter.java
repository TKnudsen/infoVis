package com.github.TKnudsen.infoVis.view.painters.dendrogram;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RectangularShape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.interaction.IClickSelection;
import com.github.TKnudsen.infoVis.view.interaction.IRectangleSelection;
import com.github.TKnudsen.infoVis.view.interaction.ISelectionVisualizer;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.tools.ColorTools;
import com.github.TKnudsen.infoVis.view.tools.DisplayTools;

/**
 * Renders any tree-shaped {@code T} as a dendrogram: the current
 * aggregation-level frontier (see {@link #setAggregationLevel(int)}) drawn
 * as filled circles, their ancestors as small dots, edges connecting each
 * drawn node to its parent, and a draggable cut line marking the frontier.
 *
 * <p>
 * Generic over any tree rather than one specific clustering data model, with
 * no dedicated node type of its own: {@code T} is whatever node type the
 * caller already has (e.g. DMandML's {@code ClusterTreeNode}), identified
 * only via {@code childrenFunction}. Value, rank, position and parent-lookup
 * are computed here into this painter's own external maps rather than
 * mutating the caller's nodes, so a structural, algorithm-side tree type
 * (such as {@code ClusterTreeNode}, which is deliberately immutable) never
 * needs to carry view state itself. A node's actual content is left to
 * {@link #setNodeContentFunction}; the default draws a plain filled circle.
 *
 * @param <T> the caller's own node type
 * @version 1.0
 * @since 2026
 */
public class DendrogramPainter<T> extends ChartPainter
		implements IClickSelection<T>, IRectangleSelection<T>, ISelectionVisualizer<T> {

	private T root;
	private final Function<T, List<T>> childrenFunction;
	private final DendrogramMetric<T> metric;

	private final Map<T, Double> values = new IdentityHashMap<>();
	private final Map<T, Integer> ranks = new IdentityHashMap<>();
	private final Map<T, Point2D.Float> positions = new IdentityHashMap<>();
	private final Map<T, T> parentOf = new IdentityHashMap<>();

	private int maxNodesToDraw = 100;
	private int aggregationLevel = 1;

	private Set<T> frontier = Collections.emptySet();
	private List<T> visibleNodes = Collections.emptyList();

	// stroke-thickness tuning for drawEdges()/drawChildIndicators() -- see
	// densityDampenedStrokeSize's Javadoc
	private static final double EDGE_WIDTH_RATIO = 0.0014;
	private static final double CHILD_INDICATOR_WIDTH_RATIO = 0.0008;
	private static final double DENSITY_BASELINE_SUBTREES = 20;
	private static final float MAX_STROKE_SIZE = 6f;

	private Color edgeColor = Color.GRAY;
	private Color frontierColor = new Color(60, 60, 60);

	/**
	 * Selection and hover are both shown as outlines rather than by overriding
	 * a node's fill color: fill is the one channel {@link #fillColorFunction}
	 * already uses to carry real information (e.g. cluster identity), so
	 * overwriting it to show interaction state would both hide that
	 * information and make selected+hovered indistinguishable from each
	 * other. Selection is always a plain black outline (the same convention
	 * infoVis scatterplots use); hover is a thicker, colored outline on top.
	 */
	private Color selectionOutlineColor = Color.BLACK;
	private float selectionOutlineWidth = 2f;
	private Color highlightColor = Color.ORANGE;
	private float highlightOutlineWidth = 3f;
	/** Overrides {@link #highlightColor} with a per-node color (e.g. the node's own fill color) if set. */
	private Function<? super T, Color> highlightColorFunction;

	private Function<? super T, Color> fillColorFunction = n -> frontierColor;
	private Function<? super T, Boolean> selectedFunction;
	private Function<? super T, Boolean> highlightedFunction;
	private Function<? super T, Boolean> filteredFunction;
	private Function<? super T, ChartPainter> nodeContentFunction;

	private double minRadius = 4;
	private double maxRadius = 40;

	public void setMinRadius(double minRadius) {
		this.minRadius = minRadius;
	}

	public double getMinRadius() {
		return minRadius;
	}

	public void setMaxRadius(double maxRadius) {
		this.maxRadius = maxRadius;
	}

	public double getMaxRadius() {
		return maxRadius;
	}

	/**
	 * Ancestor/child-indicator dot sizes -- deliberately NOT derived from
	 * {@link #minRadius}/{@link #maxRadius}: those size the actual frontier
	 * circles to whatever a caller's content needs to stay legible (a pose
	 * thumbnail wants a much bigger minimum than a plain dot), but the
	 * indicator dots are a lightweight preview and should stay small
	 * regardless of how big the real circles are.
	 */
	private double ancestorDotRadius = 6;
	private double childDotRadius = 3;

	public void setAncestorDotRadius(double ancestorDotRadius) {
		this.ancestorDotRadius = ancestorDotRadius;
	}

	public double getAncestorDotRadius() {
		return ancestorDotRadius;
	}

	public void setChildDotRadius(double childDotRadius) {
		this.childDotRadius = childDotRadius;
	}

	public double getChildDotRadius() {
		return childDotRadius;
	}

	/** Radius of a filtered-out frontier node's outline (see {@link #drawFrontierNodes}); defaults to twice {@link #ancestorDotRadius}, but independent of it from then on. */
	private double filteredFrontierOutlineRadius = ancestorDotRadius * 2;

	public void setFilteredFrontierOutlineRadius(double filteredFrontierOutlineRadius) {
		this.filteredFrontierOutlineRadius = filteredFrontierOutlineRadius;
	}

	public double getFilteredFrontierOutlineRadius() {
		return filteredFrontierOutlineRadius;
	}

	/**
	 * Whether to preview, for every currently-visible frontier node, where its
	 * direct children would land if expanded one level further. Off by default
	 * since it adds visual noise a caller may not want.
	 */
	private boolean showChildNodeIndicators = false;

	/** Whether to draw the small dots marking ancestor (not-currently-split) nodes above the frontier. On by default. */
	private boolean showParentNodeIndicators = true;

	/**
	 * Y position (in this painter's own coordinate space) of the draggable
	 * aggregation-level cut line: the line's position is the state a drag
	 * directly controls, with {@link #aggregationLevel} following from where it
	 * lands (see {@link #dragCutLineTo(float)}), not the other way around.
	 * {@code NaN} until something has been laid out.
	 */
	private float cutLineY = Float.NaN;

	private Color cutLineColor = Color.DARK_GRAY;

	/**
	 * Whether a cut-line drag is currently in progress -- gates the threshold
	 * lines below, so they only appear while actively dragging.
	 */
	private boolean cutLineDragging = false;

	private Color thresholdLineColor = Color.GRAY;

	/**
	 * @param root             the tree's root
	 * @param childrenFunction a node's children, or an empty/null list for a leaf
	 * @param metric           supplies each leaf's own value; internal values are aggregated from it
	 */
	public DendrogramPainter(T root, Function<T, List<T>> childrenFunction, DendrogramMetric<T> metric) {
		this.childrenFunction = childrenFunction;
		this.metric = metric;
		setRoot(root);
	}

	public void setRoot(T root) {
		this.root = root;
		recomputeStructure();
		recomputeFrontier();
		relayout();
		recomputeCutLineY();
	}

	public T getRoot() {
		return root;
	}

	private void recomputeStructure() {
		values.clear();
		ranks.clear();
		parentOf.clear();
		if (root == null)
			return;
		DendrogramValues.computeValues(root, childrenFunction, metric, values);
		DendrogramValues.computeRanks(root, childrenFunction, values, ranks);
		buildParentOf(root);
	}

	private void buildParentOf(T node) {
		List<T> children = childrenFunction.apply(node);
		if (children == null)
			return;
		for (T child : children) {
			parentOf.put(child, node);
			buildParentOf(child);
		}
	}

	private T getParent(T node) {
		return parentOf.get(node);
	}

	/**
	 * A node ranked at or beyond this is pinned to the bottom edge by
	 * {@link DendrogramLayout}'s curve rather than laid out properly -- so this
	 * can never be dragged (via the mouse wheel) below what the current
	 * {@link #aggregationLevel}'s frontier needs, or its nodes (and the cut
	 * line along with them, since its position is derived from theirs) would
	 * collapse to the bottom even though the level itself hasn't changed. See
	 * {@link #minNodesToDrawForLevel(int)}.
	 */
	public void setMaxNodesToDraw(int maxNodesToDraw) {
		this.maxNodesToDraw = Math.max(Math.max(1, maxNodesToDraw), minNodesToDrawForLevel(aggregationLevel));
		relayout();
		// the frontier nodes' own Y positions shift under the new layout curve, so
		// the cut line must follow them to stay at the same conceptual boundary --
		// the level count itself (aggregationLevel) is untouched by zooming
		recomputeCutLineY();
	}

	public int getMaxNodesToDraw() {
		return maxNodesToDraw;
	}

	/**
	 * A safety margin, not a tight bound: {@code aggregationLevel} candidates
	 * are reached after expanding roughly that many splits, but a frontier can
	 * include nodes ranked somewhat higher than the level itself (leaves linger
	 * in the candidate set without consuming a rank the way an internal node's
	 * expansion does) -- so the draw budget is kept at several times the
	 * aggregation level rather than exactly equal to it.
	 */
	private static int minNodesToDrawForLevel(int level) {
		return level * 2;
	}

	/** How many clusters the current frontier should have (at most; fewer if the tree can't support it). */
	public void setAggregationLevel(int aggregationLevel) {
		this.aggregationLevel = Math.max(1, aggregationLevel);
		if (maxNodesToDraw < minNodesToDrawForLevel(this.aggregationLevel)) {
			maxNodesToDraw = minNodesToDrawForLevel(this.aggregationLevel);
			relayout();
		}
		recomputeFrontier();
		recomputeCutLineY();
	}

	public int getAggregationLevel() {
		return aggregationLevel;
	}

	public Set<T> getFrontier() {
		return frontier;
	}

	/** @return the cut line's current Y position, or {@code NaN} if nothing has been laid out yet */
	public float getCutLineY() {
		return cutLineY;
	}

	public void setCutLineColor(Color cutLineColor) {
		this.cutLineColor = cutLineColor;
	}

	/**
	 * Drags the cut line to {@code y} and re-derives the aggregation level from
	 * it: every currently laid-out node at or above {@code y} counts, the same
	 * way {@code DendrogramMainPanel.updateAggregationLevelFromVerticalSlider}
	 * did. The line's position is authoritative during a drag -- unlike
	 * {@link #setAggregationLevel(int)}, this does not re-derive the line from
	 * the level afterward, so the line tracks the pointer exactly rather than
	 * snapping to a recomputed position.
	 */
	public void dragCutLineTo(float y) {
		this.cutLineY = y;

		int count = 0;
		for (T node : allLaidOutNodes()) {
			Point2D.Float p = positions.get(node);
			if (p != null && p.y <= y)
				count++;
		}

		this.aggregationLevel = Math.max(1, count);
		if (maxNodesToDraw < minNodesToDrawForLevel(aggregationLevel)) {
			maxNodesToDraw = minNodesToDrawForLevel(aggregationLevel);
			relayout();
		}
		recomputeFrontier();
	}

	/** @return every node currently drawn (frontier nodes; not ancestor/child-indicator dots) */
	public List<T> getVisibleNodes() {
		return visibleNodes;
	}

	private void recomputeFrontier() {
		if (root == null) {
			frontier = Collections.emptySet();
			visibleNodes = Collections.emptyList();
			return;
		}
		frontier = DendrogramValues.cutFrontier(root, childrenFunction, values, aggregationLevel);
		visibleNodes = DendrogramValues.getVisibleNodes(root, childrenFunction, frontier);
	}

	/**
	 * Places the cut line at the layout curve's own rank boundary for the
	 * current level -- called whenever the level changes some way other than a
	 * direct drag, so the line stays visually consistent with the level it
	 * represents.
	 *
	 * <p>
	 * Deliberately NOT derived from any actual frontier node's position: the
	 * frontier can legitimately include an early, unsplittable leaf whose own
	 * rank (and so Y, via the same curve {@link DendrogramLayout} lays every
	 * node out with) is far higher than the level number would suggest -- using
	 * such a node's position would drag the line down to it even though the
	 * level itself didn't change. Evaluating the curve directly at the rank
	 * boundary instead pins the line to where the level conceptually sits,
	 * independent of which particular nodes happen to populate the frontier.
	 */
	private void recomputeCutLineY() {
		if (root == null || getRectangle() == null) {
			cutLineY = Float.NaN;
			return;
		}
		double yAtLastIncluded = DendrogramLayout.yForRank(Math.max(0, aggregationLevel - 1), maxNodesToDraw,
				getRectangle());
		double yAtFirstExcluded = DendrogramLayout.yForRank(aggregationLevel, maxNodesToDraw, getRectangle());
		cutLineY = (float) ((yAtLastIncluded + yAtFirstExcluded) / 2);
	}

	private void relayout() {
		positions.clear();
		if (root != null && getRectangle() != null)
			DendrogramLayout.layout(root, childrenFunction, values, ranks, getRectangle(), maxNodesToDraw, positions);
	}

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);
		relayout();
		recomputeCutLineY();
	}

	public void setFillColorFunction(Function<? super T, Color> fillColorFunction) {
		this.fillColorFunction = fillColorFunction;
	}

	/** Dims a node (and the edge leading to it) when this returns true for it; no-op (nothing dimmed) if never set. */
	public void setFilteredFunction(Function<? super T, Boolean> filteredFunction) {
		this.filteredFunction = filteredFunction;
	}

	/** Draws this instead of the default filled circle for a frontier node, positioned/sized to {@code node}'s own rectangle. */
	public void setNodeContentFunction(Function<? super T, ChartPainter> nodeContentFunction) {
		this.nodeContentFunction = nodeContentFunction;
	}

	/** Draws a thicker, colored outline (see {@link #setHighlightColor}) on a node when this returns true for it -- typically hover. */
	public void setHighlightedFunction(Function<? super T, Boolean> highlightedFunction) {
		this.highlightedFunction = highlightedFunction;
	}

	public void setEdgeColor(Color edgeColor) {
		this.edgeColor = edgeColor;
	}

	public void setSelectionOutlineColor(Color selectionOutlineColor) {
		this.selectionOutlineColor = selectionOutlineColor;
	}

	public void setSelectionOutlineWidth(float selectionOutlineWidth) {
		this.selectionOutlineWidth = selectionOutlineWidth;
	}

	public void setHighlightOutlineWidth(float highlightOutlineWidth) {
		this.highlightOutlineWidth = highlightOutlineWidth;
	}

	public void setHighlightColor(Color highlightColor) {
		this.highlightColor = highlightColor;
	}

	/** @see #highlightColorFunction */
	public void setHighlightColorFunction(Function<? super T, Color> highlightColorFunction) {
		this.highlightColorFunction = highlightColorFunction;
	}

	public void setRadiusRange(double minRadius, double maxRadius) {
		this.minRadius = minRadius;
		this.maxRadius = maxRadius;
	}

	public void setShowChildNodeIndicators(boolean showChildNodeIndicators) {
		this.showChildNodeIndicators = showChildNodeIndicators;
	}

	public boolean isShowChildNodeIndicators() {
		return showChildNodeIndicators;
	}

	public void setShowParentNodeIndicators(boolean showParentNodeIndicators) {
		this.showParentNodeIndicators = showParentNodeIndicators;
	}

	public boolean isShowParentNodeIndicators() {
		return showParentNodeIndicators;
	}

	/** Set by the hosting panel while the cut line is actively being dragged; gates the threshold lines below. */
	public void setCutLineDragging(boolean cutLineDragging) {
		this.cutLineDragging = cutLineDragging;
	}

	@Override
	public void draw(Graphics2D g2) {
		super.draw(g2);

		if (root == null || getRectangle() == null)
			return;

		drawEdges(g2);
		if (showParentNodeIndicators)
			drawAncestorDots(g2);
		if (showChildNodeIndicators)
			drawChildIndicators(g2);
		drawFrontierNodes(g2);
		drawCutLine(g2);
		if (cutLineDragging)
			drawThresholdLines(g2);
	}

	/**
	 * Dashed lines at the actual centers of the two real nodes marking the
	 * nearest split (one more cluster) and merge (one fewer cluster) from the
	 * current level, so a user dragging the cut line can see exactly where the
	 * next discrete split/merge will land.
	 *
	 * <p>
	 * Deliberately NOT derived from split/merge algorithmics (an earlier
	 * version of this method picked the highest-value splittable frontier
	 * member / the node dropped by {@code cutFrontier(level - 1)}): the node
	 * that would actually split or merge next can sit anywhere in value order,
	 * not necessarily near the cut line at all, which produced lines nowhere
	 * near where a user is looking. What's wanted instead is simply the
	 * nearest already-drawn node center immediately above and below the cut
	 * line's current Y position -- a plain nearest-neighbor search over
	 * {@link #laidOutDescendantsOfVisible()} (the same node set
	 * {@link #drawEdges}/{@link #drawAncestorDots}/{@link #drawFrontierNodes}
	 * actually render, so the lines only ever land on real, visible circles).
	 */
	private void drawThresholdLines(Graphics2D g2) {
		Point2D.Float above = null;
		Point2D.Float below = null;

		for (T node : laidOutDescendantsOfVisible()) {
			Point2D.Float p = positions.get(node);
			if (p == null)
				continue;
			if (p.y <= cutLineY && (above == null || p.y > above.y))
				above = p;
			if (p.y > cutLineY && (below == null || p.y < below.y))
				below = p;
		}

		g2.setStroke(DisplayTools.standardDashedStroke);
		g2.setColor(thresholdLineColor);
		if (above != null)
			DisplayTools.drawLine(g2, (float) getRectangle().getMinX(), above.y, (float) getRectangle().getMaxX(),
					above.y);
		if (below != null)
			DisplayTools.drawLine(g2, (float) getRectangle().getMinX(), below.y, (float) getRectangle().getMaxX(),
					below.y);
	}

	/**
	 * Stroke width for {@link #drawEdges}/{@link #drawChildIndicators}: grows
	 * with the panel's width (wider panel, chunkier hierarchy lines -- the
	 * existing, intentional behavior) but tempered by two things that weren't
	 * previously accounted for at all: (1) a lower per-pixel ratio than
	 * before, since the raw linear growth read as overly thick at large
	 * widths; (2) a density factor that shrinks the result further once
	 * {@link #frontier}'s size (the number of currently visible clusters/
	 * subtrees) exceeds {@link #DENSITY_BASELINE_SUBTREES} -- at 20 subtrees
	 * or fewer this is a no-op (factor 1.0), but at 80 it's roughly half,
	 * and at 200 roughly a third, since a dense many-subtree dendrogram
	 * otherwise reads as pure hierarchy structure with no room left to
	 * actually see anything else. Floored at 1px, capped at {@link
	 * #MAX_STROKE_SIZE} regardless of width.
	 */
	private float densityDampenedStrokeSize(double widthRatio) {
		double raw = getRectangle().getWidth() * widthRatio;
		double densityFactor = Math.min(1.0, Math.sqrt(DENSITY_BASELINE_SUBTREES / Math.max(1, frontier.size())));
		return (float) Math.max(1.0, Math.min(MAX_STROKE_SIZE, raw * densityFactor));
	}

	/** For every frontier node, a faint preview edge+dot at each direct child's position, if already laid out. */
	private void drawChildIndicators(Graphics2D g2) {
		float strokeSize = densityDampenedStrokeSize(CHILD_INDICATOR_WIDTH_RATIO);
		g2.setStroke(new BasicStroke(strokeSize));

		for (T node : visibleNodes) {
			Point2D.Float parentPos = positions.get(node);
			if (parentPos == null)
				continue;

			List<T> children = childrenFunction.apply(node);
			if (children == null)
				continue;

			for (T child : children) {
				Point2D.Float childPos = positions.get(child);
				if (childPos == null)
					continue;

				boolean dimmed = isFiltered(child);
				Color lineColor = ColorTools.setAlpha(edgeColor, dimmed ? 0.15f : 0.4f);
				g2.setColor(lineColor);
				DisplayTools.drawLine(g2, parentPos.x, parentPos.y, childPos.x, parentPos.y);
				DisplayTools.drawLine(g2, childPos.x, parentPos.y, childPos.x, childPos.y);

				double r = childDotRadius();
				Color childBase = fillColorFunction == null ? edgeColor.darker() : fillColorFunction.apply(child);
				if (dimmed) {
					g2.setStroke(new BasicStroke(1f));
					DisplayTools.drawPoint(g2, childPos.x, childPos.y, r, childBase, false);
				} else
					DisplayTools.drawPoint(g2, childPos.x, childPos.y, r, childBase, true);
			}
		}
	}

	private void drawCutLine(Graphics2D g2) {
		if (Float.isNaN(cutLineY))
			return;

		g2.setColor(cutLineColor);
		g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f,
				new float[] { 6.0f, 4.0f }, 0.0f));
		DisplayTools.drawLine(g2, (float) getRectangle().getMinX(), cutLineY, (float) getRectangle().getMaxX(),
				cutLineY);

		String label = "Aggregation Level: " + aggregationLevel;
		g2.setFont(getFont());
		g2.setColor(cutLineColor.darker());
		g2.drawString(label, (float) getRectangle().getMinX() + 4, cutLineY - 4);
	}

	private void drawEdges(Graphics2D g2) {
		float strokeSize = densityDampenedStrokeSize(EDGE_WIDTH_RATIO);
		g2.setStroke(new BasicStroke(strokeSize));

		for (T node : laidOutDescendantsOfVisible()) {
			T parent = getParent(node);
			Point2D.Float p2 = positions.get(node);
			Point2D.Float p1 = parent == null ? null : positions.get(parent);
			if (parent == null || p1 == null || p2 == null)
				continue;

			boolean dimmed = isFiltered(node) || isFiltered(parent);
			Color color = frontier.contains(node) ? edgeColor.darker() : edgeColor;
			if (dimmed)
				color = ColorTools.setAlpha(color, 0.25f);

			g2.setColor(color);
			DisplayTools.drawLine(g2, p1.x, p1.y, p2.x, p1.y);
			DisplayTools.drawLine(g2, p2.x, p1.y, p2.x, p2.y);
		}
	}

	/** every laid-out node reachable from the root down through (and including) the frontier -- what needs an edge drawn */
	private List<T> laidOutDescendantsOfVisible() {
		List<T> result = new ArrayList<>();
		collectLaidOut(root, result);
		return result;
	}

	private void collectLaidOut(T node, List<T> out) {
		out.add(node);
		if (frontier.contains(node) || ranks.getOrDefault(node, 0) >= maxNodesToDraw)
			return;
		List<T> children = childrenFunction.apply(node);
		if (children != null)
			for (T child : children)
				collectLaidOut(child, out);
	}

	/**
	 * Every node that actually has a position -- bounded only by
	 * {@code maxNodesToDraw}, the same stopping rule {@link DendrogramLayout}
	 * itself uses, and deliberately NOT by the current frontier the way
	 * {@link #laidOutDescendantsOfVisible()} is. {@link #dragCutLineTo(float)}
	 * needs this one: counting against a frontier-bounded traversal creates a
	 * feedback loop -- drag the line above the root and the frontier collapses
	 * to just {@code {root}}, after which a frontier-bounded traversal can
	 * never see past the root again on any later drag, permanently stuck at
	 * level 1.
	 */
	private List<T> allLaidOutNodes() {
		List<T> result = new ArrayList<>();
		collectLaidOutByRank(root, result);
		return result;
	}

	private void collectLaidOutByRank(T node, List<T> out) {
		out.add(node);
		if (ranks.getOrDefault(node, 0) >= maxNodesToDraw)
			return;
		List<T> children = childrenFunction.apply(node);
		if (children != null)
			for (T child : children)
				collectLaidOutByRank(child, out);
	}

	private void drawAncestorDots(Graphics2D g2) {
		for (T node : laidOutDescendantsOfVisible()) {
			Point2D.Float p = positions.get(node);
			if (frontier.contains(node) || p == null)
				continue;

			double r = ancestorDotRadius();
			Color base = fillColorFunction == null ? edgeColor.darker() : fillColorFunction.apply(node);
			if (isFiltered(node)) {
				// an outline in the node's own color, not a dimmed fill -- consistent
				// with how a filtered frontier node is drawn (see drawFrontierNodes)
				g2.setStroke(new BasicStroke(1f));
				DisplayTools.drawPoint(g2, p.x, p.y, r, base, false);
			} else
				DisplayTools.drawPoint(g2, p.x, p.y, r, base, true);
		}
	}

	/** @return the frontier circle radius for {@code node}, scaled by its value relative to the current frontier's largest */
	private double frontierRadius(T node) {
		double maxValue = 1;
		for (T n : visibleNodes)
			maxValue = Math.max(maxValue, values.getOrDefault(n, 0.0));
		double value = values.getOrDefault(node, 0.0);
		return minRadius + (maxRadius - minRadius) * Math.sqrt(value / maxValue);
	}

	private double ancestorDotRadius() {
		return ancestorDotRadius;
	}

	private double childDotRadius() {
		return childDotRadius;
	}

	private void drawFrontierNodes(Graphics2D g2) {
		for (T node : visibleNodes) {
			Point2D.Float p = positions.get(node);
			if (p == null)
				continue;

			double radius = frontierRadius(node);
			boolean filtered = isFiltered(node);

			// a filtered node always falls back to the plain dimmed circle below --
			// a custom node painter (e.g. a pose-thumbnail badge) has no generic way
			// to be "dimmed", so without this, filtering a node with content would
			// draw it completely unchanged
			boolean contentDrawn = false;
			if (!filtered && nodeContentFunction != null) {
				ChartPainter content = nodeContentFunction.apply(node);
				if (content != null) {
					content.setRectangle(new Rectangle2D.Double(p.x - radius, p.y - radius, radius * 2, radius * 2));
					content.draw(g2);
					contentDrawn = true;
				}
			}

			if (!contentDrawn && filtered) {
				// a small outline in the node's own color, not a filled circle at the
				// full frontier radius -- a filtered-out node is absent, not just
				// dimmed, so it shouldn't compete visually with the actual
				// (unfiltered) frontier circles, and gray would lose which node it is
				Color base = fillColorFunction == null ? frontierColor : fillColorFunction.apply(node);
				g2.setStroke(new BasicStroke(1f));
				DisplayTools.drawPoint(g2, p.x, p.y, filteredFrontierOutlineRadius, base, false);
			} else if (!contentDrawn) {
				Color fill = fillColorFunction == null ? frontierColor : fillColorFunction.apply(node);
				DisplayTools.drawPoint(g2, p.x, p.y, radius, fill, true);
			}

			// drawn regardless of which content path above was taken -- a custom
			// node painter (e.g. a pose-thumbnail badge) must not hide selection
			// or hover state behind its own fill
			boolean selected = selectedFunction != null && Boolean.TRUE.equals(selectedFunction.apply(node));
			boolean highlighted = highlightedFunction != null && Boolean.TRUE.equals(highlightedFunction.apply(node));

			if (selected) {
				g2.setStroke(new BasicStroke(selectionOutlineWidth));
				g2.setColor(selectionOutlineColor);
				g2.draw(new Ellipse2D.Double(p.x - radius, p.y - radius, radius * 2, radius * 2));
			}
			if (highlighted) {
				g2.setStroke(new BasicStroke(highlightOutlineWidth));
				g2.setColor(highlightColorFunction == null ? highlightColor : highlightColorFunction.apply(node));
				g2.draw(new Ellipse2D.Double(p.x - radius, p.y - radius, radius * 2, radius * 2));
			}
		}
	}

	private boolean isFiltered(T node) {
		return filteredFunction != null && Boolean.TRUE.equals(filteredFunction.apply(node));
	}

	@Override
	public List<T> getElementsAtPoint(Point p) {
		List<T> result = new ArrayList<>();
		if (p == null)
			return result;

		double bestDistance = Double.MAX_VALUE;
		T best = null;

		for (T node : visibleNodes) {
			Point2D.Float pos = positions.get(node);
			if (pos == null)
				continue;
			double d = p.distance(pos);
			if (d <= frontierRadius(node) && d < bestDistance) {
				bestDistance = d;
				best = node;
			}
		}

		if (showParentNodeIndicators) {
			double r = ancestorDotRadius();
			for (T node : laidOutDescendantsOfVisible()) {
				if (frontier.contains(node))
					continue;
				Point2D.Float pos = positions.get(node);
				if (pos == null)
					continue;
				double d = p.distance(pos);
				if (d <= r && d < bestDistance) {
					bestDistance = d;
					best = node;
				}
			}
		}

		if (showChildNodeIndicators) {
			double r = childDotRadius();
			for (T node : visibleNodes) {
				List<T> children = childrenFunction.apply(node);
				if (children == null)
					continue;
				for (T child : children) {
					Point2D.Float pos = positions.get(child);
					if (pos == null)
						continue;
					double d = p.distance(pos);
					if (d <= r && d < bestDistance) {
						bestDistance = d;
						best = child;
					}
				}
			}
		}

		if (best != null)
			result.add(best);
		return result;
	}

	@Override
	public List<T> getElementsInRectangle(RectangularShape rectangle) {
		return rectangle == null ? new ArrayList<>() : getElementsInShape(rectangle);
	}

	/** Same idea as {@link #getElementsInRectangle}, for an arbitrary shape -- e.g. a lasso polygon. */
	public List<T> getElementsInShape(Shape shape) {
		List<T> result = new ArrayList<>();
		if (shape == null)
			return result;

		for (T node : visibleNodes) {
			Point2D.Float pos = positions.get(node);
			if (pos != null && shape.contains(pos))
				result.add(node);
		}
		return result;
	}

	@Override
	public void setSelectedFunction(Function<? super T, Boolean> selectedFunction) {
		this.selectedFunction = selectedFunction;
	}
}
