package com.github.TKnudsen.infoVis.view.panels.dendrogram;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramMetric;
import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramPainter;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanel;
import com.github.TKnudsen.infoVis.view.tools.DisplayTools;
import com.github.TKnudsen.infoVis.view.ui.InfoVisColors;

import de.javagl.selection.SelectionListener;
import de.javagl.selection.SelectionModel;
import de.javagl.selection.SelectionModels;

/**
 * Self-contained dendrogram widget: owns a {@link DendrogramPainter}, wires
 * click/rectangle/lasso selection, right-click filter toggling, hover, the
 * draggable aggregation-level cut line (with hover cursor feedback), and
 * mouse-wheel zoom internally -- the same self-contained-widget shape
 * {@code TreemapPanel} uses.
 *
 * <p>
 * Deliberately not {@code SelectionHandler}-based for the rectangle part:
 * that class draws its red dashed marquee on every drag unconditionally,
 * which conflicted visually with dragging the cut line. Here, a left-button
 * drag that starts within {@link #setCutLineHoverTolerance} of the cut line
 * always moves the line and never starts a marquee; any other left-button
 * drag starts a marquee and never moves the line. A right-button drag always
 * lassos, anywhere (including over the cut line), since it is a different
 * button and so never competes with either left-button gesture; a plain
 * right-button click with no drag in between toggles the filter status of
 * whichever node (frontier, ancestor, or child indicator) is under the
 * pointer instead.
 *
 * <p>
 * Renders whatever tree-shaped node type {@code T} the caller already has
 * (e.g. DMandML's {@code ClusterTreeNode}) via {@code childrenFunction},
 * rather than requiring it be wrapped in a dedicated node type first.
 *
 * <p>
 * {@link #getSelectionModel()}, {@link #getHighlightModel()} and
 * {@link #getFilterModel()} all hold <em>leaves</em>, not whatever node was
 * actually interacted with: a split produces new child objects and a merge a
 * new parent object, neither identical to anything the user previously
 * selected/hovered/filtered, so tracking by display-node identity would just
 * lose that state across any level change. Acting on a currently-visible
 * node acts on every leaf beneath it; a displayed node then renders as
 * selected/highlighted/filtered (see {@link DendrogramPainter#setSelectedFunction}
 * and friends) exactly when <em>all</em> of its descendant leaves are in the
 * respective model. That one rule is also what makes a split/merge keep each
 * state consistent with no special-case code: a split's children trivially
 * inherit a fully-in-model parent's leaves (so both render accordingly),
 * while a merge's parent renders accordingly only if every child that merged
 * into it was itself fully in that model.
 *
 * <p>
 * All three models can be constructed externally and shared across several
 * {@code DendrogramPanel} instances (see the four-argument-plus constructor)
 * -- e.g. two panels showing the same tree at different zoom levels, kept in
 * sync: selecting, hovering or filtering in one is reflected in the other,
 * since both read/write the same underlying model and both repaint whenever
 * it changes (via {@link SelectionModel#addSelectionListener}).
 *
 * @param <T> the caller's own node type
 * @version 1.0
 * @since 2026
 */
public class DendrogramPanel<T> extends InfoVisChartPanel {

	private static final long serialVersionUID = 1L;

	private final DendrogramPainter<T> dendrogramPainter;
	private final Function<T, List<T>> childrenFunction;
	private final SelectionModel<T> selectionModel;
	private final SelectionModel<T> highlightModel;
	private final SelectionModel<T> filterModel;

	private Consumer<T> onNodeClicked;
	/** Fired whenever a right-click toggles a node's filter status, with the toggled-to status -- lets a caller mirror the leaf-based {@link #filterModel} into a differently-shaped filter representation of its own. */
	private BiConsumer<T, Boolean> onNodeFilterToggled;
	/** Fired whenever dragging the cut line changes the aggregation level, with the new level -- lets a caller mirror this panel's own level into a differently-shaped aggregation-level state of its own (e.g. an application-wide value also driven by other views). Not fired for a programmatic {@link #setAggregationLevel(int)} call. */
	private IntConsumer onAggregationLevelChanged;

	/** How close (in pixels) the pointer must be to the cut line to grab/hover it. */
	private float cutLineHoverTolerance = 8f;
	private boolean draggingCutLine = false;

	/**
	 * When false, a left-button drag away from the cut line and a right-button
	 * drag do nothing (no marquee, no lasso) -- for a caller whose own
	 * {@link #getSelectionModel()} use doesn't need drag-based multi-select
	 * (e.g. only ever clears it after a click opens something else), and for
	 * whom the gesture is otherwise just surprising/unused chrome. A plain
	 * click still selects, and a plain right-click still toggles the filter
	 * status either way -- this only gates the two drag gestures.
	 */
	private boolean rectangleAndLassoSelectionEnabled = true;

	private Point rectangleSelectionStart;
	private Point rectangleSelectionEnd;

	/** Non-null while a right-button lasso drag is in progress. */
	private List<Point> lassoPoints;
	/** Whether the current right-button gesture has moved since the press -- distinguishes a lasso drag from a plain filter-toggle click. */
	private boolean lassoDragged = false;

	/** Avoids redundant {@link #highlightModel} writes (and so redundant repaints) while the pointer sits still over the same node. */
	private T lastHoveredNode;

	/**
	 * An additional, externally supplied highlight criterion, OR'd with {@link
	 * #highlightModel}'s own all-leaves-selected check -- see {@link
	 * #setExternalHighlightFunction(Function)}.
	 */
	private Function<? super T, Boolean> externalHighlightFunction;

	public DendrogramPanel(T root, Function<T, List<T>> childrenFunction, DendrogramMetric<T> metric) {
		this(root, childrenFunction, metric, SelectionModels.create(), SelectionModels.create(),
				SelectionModels.create());
	}

	/** @see #getSelectionModel() for what sharing one of these across panels means */
	public DendrogramPanel(T root, Function<T, List<T>> childrenFunction, DendrogramMetric<T> metric,
			SelectionModel<T> selectionModel, SelectionModel<T> highlightModel, SelectionModel<T> filterModel) {
		super();

		this.childrenFunction = childrenFunction;
		this.selectionModel = selectionModel;
		this.highlightModel = highlightModel;
		this.filterModel = filterModel;

		dendrogramPainter = new DendrogramPainter<>(root, childrenFunction, metric);
		dendrogramPainter.setHighlightColor(InfoVisColors.SELECTION_COLOR);
		dendrogramPainter.setSelectedFunction(node -> isFullyInModel(node, selectionModel));
		dendrogramPainter.setHighlightedFunction(node -> isFullyInModel(node, highlightModel)
				|| (externalHighlightFunction != null && Boolean.TRUE.equals(externalHighlightFunction.apply(node))));
		dendrogramPainter.setFilteredFunction(node -> isFullyInModel(node, filterModel));

		// each model's own listener, not a method this panel calls itself: when
		// shared, a change made via a *different* panel must repaint this one too
		selectionModel.addSelectionListener(e -> repaint());
		highlightModel.addSelectionListener(e -> repaint());
		filterModel.addSelectionListener(e -> repaint());

		addChartPainter(dendrogramPainter);
		addChartPainter(new ChartPainter() {
			@Override
			public void draw(Graphics2D g2) {
				g2.setStroke(DisplayTools.standardDashedStroke);
				g2.setColor(Color.RED);

				Rectangle2D rectangle = currentSelectionRectangle();
				if (rectangle != null)
					g2.draw(rectangle);

				Polygon lasso = currentLassoPolygon();
				if (lasso != null)
					g2.draw(lasso);
			}
		});

		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON3) {
					if (lassoDragged)
						return;
					List<T> hit = dendrogramPainter.getElementsAtPoint(e.getPoint());
					if (!hit.isEmpty())
						toggleFilter(hit.get(0));
					return;
				}
				if (e.getButton() != MouseEvent.BUTTON1)
					return;

				List<T> hit = dendrogramPainter.getElementsAtPoint(e.getPoint());
				applySelection(selectionModel, hit, e.isControlDown(), e.isShiftDown());

				if (onNodeClicked != null && !hit.isEmpty())
					onNodeClicked.accept(hit.get(0));
			}

			@Override
			public void mousePressed(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON3) {
					if (rectangleAndLassoSelectionEnabled) {
						lassoDragged = false;
						lassoPoints = new ArrayList<>();
						lassoPoints.add(e.getPoint());
					}
					return;
				}
				if (e.getButton() != MouseEvent.BUTTON1)
					return;

				draggingCutLine = isNearCutLine(e.getY());
				dendrogramPainter.setCutLineDragging(draggingCutLine);
				if (!draggingCutLine && rectangleAndLassoSelectionEnabled) {
					rectangleSelectionStart = e.getPoint();
					rectangleSelectionEnd = e.getPoint();
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (lassoPoints != null) {
					Polygon lasso = currentLassoPolygon();
					lassoPoints = null;
					if (lasso != null)
						applySelection(selectionModel, dendrogramPainter.getElementsInShape(lasso),
								e.isControlDown(), e.isShiftDown());
					return;
				}

				draggingCutLine = false;
				dendrogramPainter.setCutLineDragging(false);

				Rectangle2D rectangle = currentSelectionRectangle();
				rectangleSelectionStart = null;
				rectangleSelectionEnd = null;
				if (rectangle != null) {
					applySelection(selectionModel, dendrogramPainter.getElementsInRectangle(rectangle),
							e.isControlDown(), e.isShiftDown());
					repaint();
				}
			}

			@Override
			public void mouseExited(MouseEvent e) {
				if (lastHoveredNode != null) {
					lastHoveredNode = null;
					highlightModel.clear();
				}
			}
		});

		addMouseMotionListener(new MouseMotionAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				if (lassoPoints != null) {
					lassoDragged = true;
					lassoPoints.add(e.getPoint());
					repaint();
				} else if (draggingCutLine) {
					int levelBefore = dendrogramPainter.getAggregationLevel();
					dendrogramPainter.dragCutLineTo(e.getY());
					if (onAggregationLevelChanged != null && dendrogramPainter.getAggregationLevel() != levelBefore)
						onAggregationLevelChanged.accept(dendrogramPainter.getAggregationLevel());
					repaint();
				} else if (rectangleSelectionStart != null) {
					rectangleSelectionEnd = e.getPoint();
					repaint();
				}
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				setCursor(isNearCutLine(e.getY()) ? Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)
						: Cursor.getDefaultCursor());

				List<T> hit = dendrogramPainter.getElementsAtPoint(e.getPoint());
				T node = hit.isEmpty() ? null : hit.get(0);
				if (node != lastHoveredNode) {
					lastHoveredNode = node;
					highlightModel.setSelection(node == null ? List.of() : leavesUnder(List.of(node)));
				}
			}
		});

		// wheel changes how much of the tree is laid out at all (the "zoom"), not
		// the aggregation level -- dragging the cut line does that, a deliberate
		// split between the two controls
		addMouseWheelListener(new MouseWheelListener() {
			@Override
			public void mouseWheelMoved(MouseWheelEvent e) {
				int maxNodesToDraw = dendrogramPainter.getMaxNodesToDraw();
				dendrogramPainter.setMaxNodesToDraw(e.getWheelRotation() > 0 ? maxNodesToDraw + 5
						: Math.max(1, maxNodesToDraw - 5));
				repaint();
			}
		});
	}

	private boolean isNearCutLine(int y) {
		float cutLineY = dendrogramPainter.getCutLineY();
		return !Float.isNaN(cutLineY) && Math.abs(y - cutLineY) < cutLineHoverTolerance;
	}

	private Rectangle2D currentSelectionRectangle() {
		if (rectangleSelectionStart == null || rectangleSelectionEnd == null)
			return null;
		double minX = Math.min(rectangleSelectionStart.x, rectangleSelectionEnd.x);
		double minY = Math.min(rectangleSelectionStart.y, rectangleSelectionEnd.y);
		double width = Math.abs(rectangleSelectionStart.x - rectangleSelectionEnd.x);
		double height = Math.abs(rectangleSelectionStart.y - rectangleSelectionEnd.y);
		return new Rectangle2D.Double(minX, minY, width, height);
	}

	private Polygon currentLassoPolygon() {
		if (lassoPoints == null || lassoPoints.size() < 3)
			return null;
		int[] xs = new int[lassoPoints.size()];
		int[] ys = new int[lassoPoints.size()];
		for (int i = 0; i < lassoPoints.size(); i++) {
			xs[i] = lassoPoints.get(i).x;
			ys[i] = lassoPoints.get(i).y;
		}
		return new Polygon(xs, ys, xs.length);
	}

	private void applySelection(SelectionModel<T> model, List<T> hit, boolean ctrlDown, boolean shiftDown) {
		List<T> leaves = leavesUnder(hit);
		if (ctrlDown && !shiftDown)
			model.addToSelection(leaves);
		else if (!ctrlDown && shiftDown)
			model.removeFromSelection(leaves);
		else if (!ctrlDown && !shiftDown)
			model.setSelection(leaves);
	}

	/** Filters (or un-filters) every leaf under {@code node}: un-filters if all of them already are, filters them otherwise. */
	private void toggleFilter(T node) {
		List<T> leaves = leavesUnder(List.of(node));
		boolean wasFiltered = isFullyInModel(node, filterModel);
		if (wasFiltered)
			filterModel.removeFromSelection(leaves);
		else
			filterModel.addToSelection(leaves);

		if (onNodeFilterToggled != null)
			onNodeFilterToggled.accept(node, !wasFiltered);
	}

	private List<T> leavesUnder(List<T> nodes) {
		List<T> result = new ArrayList<>();
		for (T node : nodes)
			collectLeaves(node, result);
		return result;
	}

	private void collectLeaves(T node, List<T> out) {
		List<T> children = childrenFunction.apply(node);
		if (children == null || children.isEmpty()) {
			out.add(node);
			return;
		}
		for (T child : children)
			collectLeaves(child, out);
	}

	/** @return whether every leaf under {@code node} is in {@code model} -- see the class Javadoc. */
	private boolean isFullyInModel(T node, SelectionModel<T> model) {
		List<T> children = childrenFunction.apply(node);
		if (children == null || children.isEmpty())
			return model.isSelected(node);
		for (T child : children)
			if (!isFullyInModel(child, model))
				return false;
		return true;
	}

	public void setCutLineHoverTolerance(float cutLineHoverTolerance) {
		this.cutLineHoverTolerance = cutLineHoverTolerance;
	}

	public DendrogramPainter<T> getDendrogramPainter() {
		return dendrogramPainter;
	}

	public SelectionModel<T> getSelectionModel() {
		return selectionModel;
	}

	/** Holds whatever leaf the pointer currently sits over (empty when none); see the class Javadoc for sharing it across panels. */
	public SelectionModel<T> getHighlightModel() {
		return highlightModel;
	}

	/** Holds every currently filtered-out leaf, toggled by a plain right-click (not a lasso drag); see the class Javadoc for sharing it across panels. */
	public SelectionModel<T> getFilterModel() {
		return filterModel;
	}

	/** @see #rectangleAndLassoSelectionEnabled */
	public void setRectangleAndLassoSelectionEnabled(boolean rectangleAndLassoSelectionEnabled) {
		this.rectangleAndLassoSelectionEnabled = rectangleAndLassoSelectionEnabled;
	}

	/**
	 * The min/max badge radius {@link DendrogramPainter#frontierRadius} scales
	 * every frontier node's content badge between (its own subtree "value"
	 * normalized against the largest currently visible, not a fixed size) --
	 * the only global lever over badge size this panel exposes, since the
	 * radius itself is computed per node internally and not interceptable
	 * from outside. A caller scaling badge size uniformly (e.g. a "bigger
	 * poses" menu action) should scale both ends of this range by the same
	 * factor to keep the min/max proportion unchanged.
	 */
	public void setRadiusRange(double minRadius, double maxRadius) {
		dendrogramPainter.setRadiusRange(minRadius, maxRadius);
		repaint();
	}

	/**
	 * An additional highlight criterion evaluated per frontier node directly
	 * (not via {@link #getHighlightModel()}'s all-structural-leaves-selected
	 * check), OR'd with it -- for a caller that already knows, by some other
	 * means, that a given node should read as highlighted (e.g. a cross-view
	 * selection bridged through a different granularity, where requiring every
	 * leaf to match would almost never be true). Does not repaint by itself;
	 * call {@link #repaint()} after changing whatever state the function reads.
	 */
	public void setExternalHighlightFunction(Function<? super T, Boolean> externalHighlightFunction) {
		this.externalHighlightFunction = externalHighlightFunction;
	}

	/**
	 * Convenience for {@code getSelectionModel().addSelectionListener(listener)}
	 * -- fires whenever the user (left-)clicks, rectangle-, or lasso-selects a
	 * node in this panel, or (if the selection model is shared) in another
	 * linked panel. The event's leaves are the model's raw contents; see the
	 * class Javadoc for how a leaf set maps onto a currently-displayed node.
	 */
	public void addSelectionListener(SelectionListener<T> listener) {
		selectionModel.addSelectionListener(listener);
	}

	public void removeSelectionListener(SelectionListener<T> listener) {
		selectionModel.removeSelectionListener(listener);
	}

	/** Convenience for {@code getHighlightModel().addSelectionListener(listener)} -- fires on hover; see {@link #getHighlightModel()}. */
	public void addHighlightListener(SelectionListener<T> listener) {
		highlightModel.addSelectionListener(listener);
	}

	public void removeHighlightListener(SelectionListener<T> listener) {
		highlightModel.removeSelectionListener(listener);
	}

	/** Convenience for {@code getFilterModel().addSelectionListener(listener)} -- fires on right-click filter toggling; see {@link #getFilterModel()}. */
	public void addFilterListener(SelectionListener<T> listener) {
		filterModel.addSelectionListener(listener);
	}

	public void removeFilterListener(SelectionListener<T> listener) {
		filterModel.removeSelectionListener(listener);
	}

	public void setFillColorFunction(Function<? super T, Color> fillColorFunction) {
		dendrogramPainter.setFillColorFunction(fillColorFunction);
	}

	public void setNodeContentFunction(Function<? super T, ChartPainter> nodeContentFunction) {
		dendrogramPainter.setNodeContentFunction(nodeContentFunction);
	}

	/** @see DendrogramPainter#setHighlightColorFunction(Function) */
	public void setHighlightColorFunction(Function<? super T, Color> highlightColorFunction) {
		dendrogramPainter.setHighlightColorFunction(highlightColorFunction);
	}

	/** Toggles a preview, for every currently-visible frontier node, of where its direct children would land one level deeper. */
	public void setShowChildNodeIndicators(boolean showChildNodeIndicators) {
		dendrogramPainter.setShowChildNodeIndicators(showChildNodeIndicators);
		repaint();
	}

	public boolean isShowChildNodeIndicators() {
		return dendrogramPainter.isShowChildNodeIndicators();
	}

	/** Toggles the small dots marking ancestor (not-currently-split) nodes above the frontier. */
	public void setShowParentNodeIndicators(boolean showParentNodeIndicators) {
		dendrogramPainter.setShowParentNodeIndicators(showParentNodeIndicators);
		repaint();
	}

	public boolean isShowParentNodeIndicators() {
		return dendrogramPainter.isShowParentNodeIndicators();
	}

	public void setAggregationLevel(int aggregationLevel) {
		dendrogramPainter.setAggregationLevel(aggregationLevel);
		repaint();
	}

	public int getAggregationLevel() {
		return dendrogramPainter.getAggregationLevel();
	}

	/** Fired on a single click, with the clicked node (the one nearest the pointer within its radius), if any. */
	public void setOnNodeClicked(Consumer<T> onNodeClicked) {
		this.onNodeClicked = onNodeClicked;
	}

	/** @see #onNodeFilterToggled */
	public void setOnNodeFilterToggled(BiConsumer<T, Boolean> onNodeFilterToggled) {
		this.onNodeFilterToggled = onNodeFilterToggled;
	}

	/** @see #onAggregationLevelChanged */
	public void setOnAggregationLevelChanged(IntConsumer onAggregationLevelChanged) {
		this.onAggregationLevelChanged = onAggregationLevelChanged;
	}
}
