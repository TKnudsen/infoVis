package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RectangularShape;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;

import javax.swing.SwingWorker;
import javax.swing.Timer;

import com.github.TKnudsen.graphLayouts.quality.GraphLayoutQualityTools;
import com.github.TKnudsen.graphLayouts.quality.GraphLayoutQualityTools.EdgeLengths;
import com.github.TKnudsen.infoVis.view.interaction.IClickSelection;
import com.github.TKnudsen.infoVis.view.interaction.IRectangleSelection;
import com.github.TKnudsen.infoVis.view.interaction.handlers.HighlightHandler;
import com.github.TKnudsen.infoVis.view.interaction.handlers.SelectionHandler;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.panels.layout.edge.CurvedArrowEdgeDrawer;
import com.github.TKnudsen.infoVis.view.panels.layout.edge.EdgeDrawer;
import com.github.TKnudsen.infoVis.view.panels.layout.forces.DensityNormalizedPairwiseRepulsionForce;
import com.github.TKnudsen.infoVis.view.panels.layout.forces.EdgeAttractionForce;
import com.github.TKnudsen.infoVis.view.panels.layout.forces.ShapeBoundsRepulsionForce;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationTheme;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeHandler;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager.Subscription;
import de.javagl.layoutanalyzer.Layout;

import de.javagl.geom.ArrowCreator;
import de.javagl.geom.Arrows;
import de.javagl.geom.Points;
import de.javagl.layoutanalyzer.AspectData;
import de.javagl.layoutanalyzer.Layouter;
import de.javagl.layoutanalyzer.LayouterListener;
import de.javagl.layoutanalyzer.LayouterTask;
import de.javagl.layoutanalyzer.aspects.Aspect;
import de.javagl.layoutanalyzer.aspects.PairwiseRepulsionForce;
import de.javagl.layoutanalyzer.aspects.ShapeBoundsBorderRepulsionForce;
import de.javagl.layoutanalyzer.aspects.TargetPositionForce;
import de.javagl.layoutanalyzer.objects.LayoutObject;
import de.javagl.selection.SelectionModel;
import de.javagl.swing.tasks.runner.TaskRunner;
import de.javagl.swing.tasks.runner.TaskRunnerController;
import de.javagl.layoutanalyzer.utils.Colors;

/**
 * Generic node-link diagram: positions arbitrary objects {@code T} using the
 * two-step "projection, then local declutter via physics" approach -- each node
 * is pulled toward an externally supplied target position (typically a
 * dimensionality-reduction/projection coordinate) by a
 * {@link TargetPositionForce}, while
 * {@link PairwiseRepulsionForce}/{@link ShapeBoundsRepulsionForce}/{@link ShapeBoundsBorderRepulsionForce}
 * keep nodes from overlapping each other or the diagram's border -- a
 * continuous, animated refinement (via {@code de.javagl.layoutanalyzer}'s
 * {@link Layouter} running on a background {@link TaskRunner}), not a one-shot
 * layout.
 *
 * <p>
 * Generalizes {@code relation-discovery}'s {@code BinGraphCanvas} (the
 * `Bin`-specific node-link diagram this is modeled on) to an arbitrary node
 * type, using the same {@code ChartPainter}-per-node rendering
 * ({@link PainterLayoutObject}/{@link PainterLayoutPanel}) and the same {@code
 * SelectionHandler}/{@code HighlightHandler} over {@code SelectionModel}
 * interaction pattern, injected rather than hardcoded. Cluster outlines and
 * cluster-centroid edges (bin-specific concepts) are intentionally left out of
 * this base; a subclass can add them the same way {@code BinGraphCanvas} does
 * for bins.
 * </p>
 *
 * <p>
 * Target positions are expected in the relative [0,1] x [0,1] range (the same
 * contract a projection/dimensionality-reduction store typically already
 * returns), scaled internally to a fixed {@link #setWorldSize(double, double)
 * world size} for the physics simulation -- kept independent of the on-screen
 * pixel size so that {@link #zoomBy(double, Point)}/panning do not require
 * re-running the simulation.
 * </p>
 *
 * @param <T> the node type
 * @version 1.16
 * @since 2026
 */
public class NodeLinkDiagram<T> extends PainterLayoutPanel
		implements IClickSelection<T>, IRectangleSelection<T>, VisualizationThemeHandler {

	private static final long serialVersionUID = 1L;

	private static final double DEFAULT_WORLD_WIDTH = 1000;
	private static final double DEFAULT_WORLD_HEIGHT = 1000;
	private static final double BORDER_MARGIN_RATIO = 0.15;
	private static final double PAIRWISE_REPULSION_DISTANCE_RATIO = 0.3;
	private static final double ARROW_HEAD_LENGTH_RATIO = 0.015;
	private static final double ARROW_HEAD_WIDTH_RATIO = 0.01;

	private static final double TARGET_POSITION_WEIGHT = 1.0;
	private static final double PAIRWISE_REPULSION_WEIGHT = 0.6;
	private static final double SHAPE_BOUNDS_REPULSION_WEIGHT = 0.2;
	private static final double BORDER_REPULSION_WEIGHT = 0.15;
	private static final double EDGE_ATTRACTION_WEIGHT = 0.3;

	private static final double MIN_ZOOM = 0.2;
	private static final double MAX_ZOOM = 8.0;
	private static final double ZOOM_FACTOR = 1.15;

	private static final double DEFAULT_NODE_SIZE = 40;

	// ==================== THEME ====================

	private final VisualizationThemeManager themeManager;
	private volatile VisualizationTheme currentTheme;
	private Subscription themeSubscription;

	// ==================== NODES ====================

	private final Function<T, Point2D> targetPositionProvider;
	private final Function<T, ChartPainter> painterFactory;
	private final ToDoubleBiFunction<? super T, ? super T> edgeWeightFunction;

	private final Map<T, Long> nodeIds = new IdentityHashMap<>();
	private final Map<Long, T> idsToNodes = new java.util.HashMap<>();
	private long nextId = 0;

	private double worldWidth = DEFAULT_WORLD_WIDTH;
	private double worldHeight = DEFAULT_WORLD_HEIGHT;
	private boolean worldSizeExplicitlySet = false;
	private double defaultNodeWidth = DEFAULT_NODE_SIZE;
	private double defaultNodeHeight = DEFAULT_NODE_SIZE;

	/**
	 * See {@link #setSizeWeightFunction(ToDoubleFunction)}. Null (the default)
	 * means every node stays at
	 * {@link #defaultNodeWidth}/{@link #defaultNodeHeight}.
	 */
	private ToDoubleFunction<T> sizeWeightOf = null;
	/** See {@link #setSizeWeightScale(double)}. */
	private double sizeWeightScale = 0.0;

	// ==================== INTERACTION ====================

	private final SelectionHandler<T> selectionHandler;
	private final HighlightHandler<T> highlightHandler;

	private boolean drawEdges = false;
	private boolean rectangleSelectionEnabled = true;
	/** @see #setEdgeHighlightDeemphasis(double) */
	private double edgeHighlightDeemphasis = 0.15;
	private EdgeDrawer<T> edgeDrawer = new CurvedArrowEdgeDrawer<>();
	private static final String[] QUALITY_CRITERIA = { "\u2191 Nodes", "\u2191 Edges",
			"\u2191 Topology preservation (r)", "\u2193 Node overlaps", "\u2193 Edge crossings",
			"\u2193 Target deviation (world units)", "\u2193 Node movement (world units/s)" };
	private static final String QUALITY_PENDING_TEXT = qualityReadout("NA", "NA", "NA", "NA", "NA", "NA", "NA");
	private String qualityAssessmentText;
	private boolean qualityAssessmentEnabled;
	private int qualityRevision;
	private SwingWorker<String, Void> qualityWorker;
	private boolean forceQualityRefreshQueued;
	private boolean forceQualityRefreshPending;
	private final Timer qualityTimer = new Timer(1000, event -> assessCurrentDiagram());
	private Map<Long, Point2D> previousQualityPositions = Map.of();
	private long previousQualitySample;

	// ==================== VIEW TRANSFORM (pan/zoom) ====================

	private double zoomScale = 1.0;
	private final Point2D.Double panOffset = new Point2D.Double(0, 0);
	private Point lastPanPoint;

	// ==================== LAYOUT ENGINE ====================

	private final Layout<LayoutObject> layout;
	private final Layouter<LayoutObject> layouter;
	private final TaskRunner taskRunner;
	private final TaskRunnerController taskRunnerController = new TaskRunnerController();

	private final TargetPositionForce targetPositionForce;
	private final DensityNormalizedPairwiseRepulsionForce pairwiseRepulsionForce;
	private final ShapeBoundsRepulsionForce shapeBoundsRepulsionForce = new ShapeBoundsRepulsionForce();
	private final ShapeBoundsBorderRepulsionForce shapeBoundsBorderRepulsionForce;
	private final EdgeAttractionForce edgeAttractionForce;

	/**
	 * @param nodes                  the diagram's nodes; identity (reference), not
	 *                               {@code equals}, decides node bookkeeping
	 * @param targetPositionProvider each node's target position, relative [0,1] x
	 *                               [0,1]
	 * @param painterFactory         builds the {@link ChartPainter} for a node
	 * @param edgeWeightFunction     edge weight between two nodes, or null/NaN for
	 *                               no edge; pass null to disable edges entirely
	 * @param selectionModel         shared, persistent (click/drag-driven)
	 *                               selection
	 * @param highlightModel         shared, transient (hover-driven) highlight,
	 *                               independent of {@code selectionModel}
	 */
	public NodeLinkDiagram(List<? extends T> nodes, Function<T, Point2D> targetPositionProvider,
			Function<T, ChartPainter> painterFactory, ToDoubleBiFunction<? super T, ? super T> edgeWeightFunction,
			SelectionModel<T> selectionModel, SelectionModel<T> highlightModel) {
		this(new Layout<>(), nodes, targetPositionProvider, painterFactory, edgeWeightFunction, selectionModel,
				highlightModel);
	}

	private NodeLinkDiagram(Layout<LayoutObject> layout, List<? extends T> nodes,
			Function<T, Point2D> targetPositionProvider, Function<T, ChartPainter> painterFactory,
			ToDoubleBiFunction<? super T, ? super T> edgeWeightFunction, SelectionModel<T> selectionModel,
			SelectionModel<T> highlightModel) {
		super(layout);
		this.layout = layout;

		this.targetPositionProvider = Objects.requireNonNull(targetPositionProvider);
		this.painterFactory = Objects.requireNonNull(painterFactory);
		this.edgeWeightFunction = edgeWeightFunction;

		this.themeManager = VisualizationThemeManager.getInstance();
		this.currentTheme = themeManager.getTheme();
		this.themeSubscription = themeManager.addThemeChangeListener(this::handleThemeChange);

		for (T node : nodes)
			createNode(node);

		this.targetPositionForce = new TargetPositionForce(getLayoutObjects());
		this.targetPositionForce.setWeight(TARGET_POSITION_WEIGHT);
		refreshTargetPositions();

		this.pairwiseRepulsionForce = new DensityNormalizedPairwiseRepulsionForce(
				Math.min(worldWidth, worldHeight) * PAIRWISE_REPULSION_DISTANCE_RATIO);
		this.pairwiseRepulsionForce.setWeight(PAIRWISE_REPULSION_WEIGHT);
		this.pairwiseRepulsionForce.precomputeNeighborDensity(getLayoutObjects());

		if (edgeDrawer instanceof CurvedArrowEdgeDrawer<T> curvedArrowEdgeDrawer)
			curvedArrowEdgeDrawer.setReferenceSize(Math.min(worldWidth, worldHeight));

		this.shapeBoundsRepulsionForce.setWeight(SHAPE_BOUNDS_REPULSION_WEIGHT);

		this.shapeBoundsBorderRepulsionForce = new ShapeBoundsBorderRepulsionForce(borderRectangle());
		this.shapeBoundsBorderRepulsionForce.setWeight(BORDER_REPULSION_WEIGHT);

		this.edgeAttractionForce = new EdgeAttractionForce(new IdentityHashMap<>());
		this.edgeAttractionForce.setWeight(EDGE_ATTRACTION_WEIGHT);
		rebuildEdgeAttractionForce();

		this.layouter = new Layouter<>(layout);
		for (Aspect aspect : List.of(targetPositionForce, pairwiseRepulsionForce, shapeBoundsRepulsionForce,
				shapeBoundsBorderRepulsionForce, edgeAttractionForce))
			layouter.addAspect(aspect);

		// setLayouterData (inherited from javagl's LayoutPanel) stores the step's
		// AspectData for paintForces() and already calls repaint() itself
		for (Aspect aspect : getAspects())
			aspect.addListener(changed -> requestForceQualityRefresh());

		this.layouter.addLayouterListener(this::setLayouterData);

		LayouterTask layouterTask = new LayouterTask(layouter, this::repaint);
		this.taskRunner = new TaskRunner(layouterTask);
		this.taskRunnerController.setTaskRunner(taskRunner);

		this.selectionHandler = new SelectionHandler<>(Objects.requireNonNull(selectionModel));
		this.selectionHandler.attachTo(this);
		this.selectionHandler.setClickSelection(this);
		this.selectionHandler.setRectangleSelection(this);

		this.highlightHandler = new HighlightHandler<>(Objects.requireNonNull(highlightModel));
		this.highlightHandler.attachTo(this);
		this.highlightHandler.setHoverSelection(this);

		setShowForces(false);
		addMouseListener(panMouseListener());
		addMouseMotionListener(panMouseMotionListener());
		addMouseWheelListener(zoomMouseWheelListener());
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				// auto-fits the world to this component's actual pixel size the first
				// time it becomes known, so a caller embedding this diagram into a
				// panel much smaller (or larger) than the DEFAULT_WORLD_*
				// size doesn't have their nodes' target positions end up scattered
				// far outside the visible viewport -- a caller that explicitly chose
				// its own setWorldSize(...) is left alone, see that method
				if (!worldSizeExplicitlySet && getWidth() > 0 && getHeight() > 0)
					setWorldSizeInternal(getWidth(), getHeight());

				shapeBoundsBorderRepulsionForce.setBorder(borderRectangle());
			}
		});

		applyTheme(currentTheme);
	}

	/** Starts the background physics simulation (idempotent). */
	public void start() {
		taskRunnerController.getStartAction().actionPerformed(null);
	}

	/** Pauses the background physics simulation. */
	public void pause() {
		taskRunnerController.getPauseAction().actionPerformed(null);
	}

	public void stop() {
		taskRunnerController.getStopAction().actionPerformed(null);
	}

	/**
	 * The {@link TaskRunnerController} driving {@link #start()}/{@link #pause()}/
	 * {@link #stop()} -- exposed so callers can build buttons directly from its
	 * {@code Action}s (e.g.
	 * {@code new JButton(getTaskRunnerController().getStartAction())}) instead of a
	 * disconnected button wired to a lambda, so the button's enabled/selected state
	 * automatically reflects the simulation's real state (the start action disables
	 * itself once running; the pause action's selected state toggles with
	 * pause/resume).
	 */
	public TaskRunnerController getTaskRunnerController() {
		return taskRunnerController;
	}

	/**
	 * The node size used for a painter that has no rectangle of its own yet at
	 * creation time (see {@link #createNode}'s Javadoc comment) -- default 40x40
	 * world units. Only affects nodes added after this call; existing nodes keep
	 * whichever shape they already have.
	 */
	public void setDefaultNodeSize(double width, double height) {
		this.defaultNodeWidth = width;
		this.defaultNodeHeight = height;
	}

	/**
	 * Lets each node's rendered size vary with a caller-supplied per-node value
	 * (e.g. cluster size) around
	 * {@link #defaultNodeWidth}/{@link #defaultNodeHeight}, instead of every node
	 * sharing one fixed size -- ported from {@code relation-discovery}'s own
	 * bin-glyph "interestingness" sizing ({@code BinGraphCanvas#refreshBinShapes}),
	 * generalized to any {@code T} and any caller-chosen weight. Null (the default)
	 * disables weighting entirely: every node stays at the plain default size,
	 * exactly today's behavior.
	 *
	 * @param sizeWeightOf the per-node weight (any scale; only relative differences
	 *                     across the CURRENT node set matter, since it's normalized
	 *                     against their own min/max every refresh) or {@code null}
	 *                     to disable weighting
	 */
	public void setSizeWeightFunction(ToDoubleFunction<T> sizeWeightOf) {
		this.sizeWeightOf = sizeWeightOf;
		refreshNodeSizes();
	}

	/**
	 * How strongly {@link #setSizeWeightFunction(ToDoubleFunction)}'s weight
	 * spreads node sizes around the default: 0 keeps every node at the default size
	 * regardless of weight (same effect as a null weight function); 1.0 spreads
	 * sizes by the full ratio {@code relation-discovery}'s own default spread uses.
	 * Values are not clamped, so a caller can exaggerate the spread beyond 1.0 if
	 * that reads better for a particular dataset.
	 */
	public void setSizeWeightScale(double sizeWeightScale) {
		this.sizeWeightScale = sizeWeightScale;
		refreshNodeSizes();
	}

	public double getSizeWeightScale() {
		return sizeWeightScale;
	}

	/**
	 * Resizes every current node from
	 * {@link #defaultNodeWidth}/{@link #defaultNodeHeight}, blended by
	 * {@link #sizeWeightOf}'s value for that node (normalized against the current
	 * node set's own min/max) and {@link #sizeWeightScale} -- same
	 * normalize-then-blend formula as {@code
	 * BinGraphCanvas#refreshBinShapes}: {@code v = 1 - scale*0.5 +
	 * normalized*scale}, so sizes spread symmetrically around the default rather
	 * than only shrinking or only growing. A no-op (leaves whatever shape each node
	 * already has) while {@link #sizeWeightOf} is null or {@link #sizeWeightScale}
	 * is not positive -- today's plain, unweighted behavior.
	 */
	private void refreshNodeSizes() {
		if (sizeWeightOf == null || !(sizeWeightScale > 0))
			return;

		List<T> nodes = getNodes();
		if (nodes.isEmpty())
			return;

		double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
		for (T node : nodes) {
			double weight = sizeWeightOf.applyAsDouble(node);
			min = Math.min(min, weight);
			max = Math.max(max, weight);
		}

		double scale = Math.min(1.0, sizeWeightScale) * 1.5;
		for (T node : nodes) {
			double weight = sizeWeightOf.applyAsDouble(node);
			double normalized = max > min ? (weight - min) / (max - min) : 0.5;
			double v = 1.0 - scale * 0.5 + normalized * scale;
			setShape(node, new Rectangle2D.Double(0, 0, defaultNodeWidth * v, defaultNodeHeight * v));
		}
	}

	/**
	 * Lets another view react to every layout tick (e.g. to stay in sync with live,
	 * animating positions).
	 */
	public void addLayouterListener(LayouterListener layouterListener) {
		layouter.addLayouterListener(layouterListener);
	}

	/**
	 * The declutter physics' force {@link Aspect}s (target-position,
	 * pairwise-repulsion, shape-bounds-repulsion, border-repulsion,
	 * edge-attraction), in the order they were added to the {@link Layouter} -- for
	 * interactive steering UIs (e.g. {@link LayoutSteeringPanel}) that expose each
	 * aspect's weight and force-quality independently.
	 */
	public List<Aspect> getAspects() {
		return List.of(targetPositionForce, pairwiseRepulsionForce, shapeBoundsRepulsionForce,
				shapeBoundsBorderRepulsionForce, edgeAttractionForce);
	}

	/**
	 * Persistent (click/drag-driven) selection -- the same model passed into the
	 * constructor.
	 */
	public SelectionModel<T> getSelectionModel() {
		return selectionHandler.getSelectionModel();
	}

	/**
	 * When false, a left-button drag no longer drags out a selection rectangle at
	 * all: no marquee is drawn, and the gesture no longer writes into
	 * {@link #getSelectionModel()} -- for a caller that only wants click selection
	 * (or no selection gesture at all) and finds the drag-rectangle both unused and
	 * visually surprising. Click selection is unaffected.
	 */
	public void setRectangleSelectionEnabled(boolean rectangleSelectionEnabled) {
		this.rectangleSelectionEnabled = rectangleSelectionEnabled;
		selectionHandler.setRectangleSelection(rectangleSelectionEnabled ? this : null);
	}

	/**
	 * Transient (hover-driven) highlight -- the same model passed into the
	 * constructor.
	 */
	public SelectionModel<T> getHighlightModel() {
		return highlightHandler.getHighlightModel();
	}

	// ==================== NODE MANAGEMENT ====================

	private PainterLayoutObject createNode(T node) {
		Long id = nextId++;
		nodeIds.put(node, id);
		idsToNodes.put(id, node);

		ChartPainter painter = painterFactory.apply(node);
		PainterLayoutObject layoutObject = new PainterLayoutObject(painter);
		// a freshly built ChartPainter typically has no rectangle of its own yet
		// (getRectangle() returns null until something calls setRectangle(...) on
		// it -- most hosting panels, including this one, are themselves that
		// "something"); without a fallback here, such a painter's node silently
		// stays a zero-area shape forever (PainterLayoutObject.getShape() defaults
		// an unset shape to (0,0,0,0)), and nothing ever becomes visible even
		// though the node is correctly positioned and painted
		Rectangle2D rectangle = painter.getRectangle();
		layoutObject.setShape(
				rectangle != null ? rectangle : new Rectangle2D.Double(0, 0, defaultNodeWidth, defaultNodeHeight));

		addLayoutObject(id, layoutObject);
		return layoutObject;
	}

	/**
	 * Adds a node after construction (e.g. the underlying dataset grew). A no-op if
	 * {@code node} is already part of this diagram. The new node is registered with
	 * the target-position force immediately (via {@link #targetPositionProvider}),
	 * so it participates in the live declutter simulation like every node added at
	 * construction time.
	 */
	public void addNode(T node) {
		invalidateQualityAssessment();
		if (nodeIds.containsKey(node))
			return;

		PainterLayoutObject layoutObject = createNode(node);

		Point2D relative = targetPositionProvider.apply(node);
		if (relative != null) {
			Point2D.Double point = new Point2D.Double(relative.getX() * worldWidth, relative.getY() * worldHeight);
			targetPositionForce.setLayoutObjectPosition(layoutObject, point);
			// a freshly created LayoutObject's actual position otherwise defaults to
			// the engine's origin, not its target -- without teleporting it there
			// immediately, it would visibly fly in from the top-left corner on every
			// add, not just settle/decongest locally the way an existing node does
			// when its target position changes (e.g. on a resize)
			layoutObject.setPosition(point);
		}

		pairwiseRepulsionForce.precomputeNeighborDensity(getLayoutObjects());
		rebuildEdgeAttractionForce();
		// the new node otherwise keeps whatever size createNode() gave it (the
		// plain default, unweighted) until something else happens to refresh
		// sizes -- only actually does anything while weighted sizing is engaged
		refreshNodeSizes();
		repaint();
	}

	/**
	 * Removes a node after construction (e.g. the underlying dataset shrank). A
	 * no-op if {@code node} is not part of this diagram.
	 */
	public void removeNode(T node) {
		invalidateQualityAssessment();
		Long id = nodeIds.remove(node);
		if (id == null)
			return;

		idsToNodes.remove(id);
		removeLayoutObject(id);

		edgeWeightCache.remove(id);
		for (Map<Long, Double> row : edgeWeightCache.values())
			row.remove(id);

		pairwiseRepulsionForce.precomputeNeighborDensity(getLayoutObjects());
		rebuildEdgeAttractionForce();
		// the remaining nodes' min/max weight normalization may have shifted now
		// that this node is gone -- same guard as addNode's own call
		refreshNodeSizes();
		repaint();
	}

	/** @return the diagram's nodes, in an unspecified order */
	public List<T> getNodes() {
		return new ArrayList<>(nodeIds.keySet());
	}

	public ChartPainter getPainter(T node) {
		PainterLayoutObject layoutObject = layoutObjectOf(node);
		return layoutObject == null ? null : layoutObject.getPainter();
	}

	/**
	 * Replaces a node's painter after construction (e.g. once an asynchronously
	 * computed, richer painter becomes available in place of a placeholder) and
	 * repaints. A no-op if {@code node} is not part of this diagram.
	 */
	public void setPainter(T node, ChartPainter painter) {
		PainterLayoutObject layoutObject = layoutObjectOf(node);
		if (layoutObject == null)
			return;

		layoutObject.setPainter(Objects.requireNonNull(painter));
		repaint();
	}

	/**
	 * Resizes a node's shape after construction (e.g. to reflect a changed
	 * data-driven size, such as an interestingness score), re-centered on its
	 * current position, and repaints. A no-op if {@code node} is not part of this
	 * diagram.
	 */
	public void setShape(T node, java.awt.Shape shape) {
		invalidateQualityAssessment();
		PainterLayoutObject layoutObject = layoutObjectOf(node);
		if (layoutObject == null)
			return;

		layoutObject.setShape(Objects.requireNonNull(shape));
		repaint();
	}

	/**
	 * @return the node's current position, relative [0,1] x [0,1] (world-space, not
	 *         on-screen pixels)
	 */
	public Point2D getLayoutPosition(T node) {
		PainterLayoutObject layoutObject = layoutObjectOf(node);
		if (layoutObject == null)
			return null;

		Point2D position = layoutObject.getPosition();
		return position == null ? null
				: new Point2D.Double(position.getX() / worldWidth, position.getY() / worldHeight);
	}

	private PainterLayoutObject layoutObjectOf(T node) {
		Long id = nodeIds.get(node);
		return id == null ? null : getLayoutObject(id);
	}

	private void refreshTargetPositions() {
		for (Map.Entry<T, Long> entry : nodeIds.entrySet()) {
			PainterLayoutObject layoutObject = getLayoutObject(entry.getValue());
			if (layoutObject == null)
				continue;

			Point2D relative = targetPositionProvider.apply(entry.getKey());
			if (relative == null)
				continue;

			targetPositionForce.setLayoutObjectPosition(layoutObject,
					new Point2D.Double(relative.getX() * worldWidth, relative.getY() * worldHeight));
		}
	}

	/**
	 * Re-reads every node's target position (e.g. after the underlying projection
	 * changed) and nudges the simulation.
	 */
	public void refreshPositions() {
		invalidateQualityAssessment();
		refreshTargetPositions();
		repaint();
	}

	public double getWorldWidth() {
		return worldWidth;
	}

	public double getWorldHeight() {
		return worldHeight;
	}

	/**
	 * World size the physics simulation runs in; independent of on-screen pixel
	 * size by default (so zoom/pan never require re-running the simulation), but a
	 * caller that never explicitly chooses one here gets it auto-fitted to this
	 * diagram's actual pixel size instead (see the component-resize handling in the
	 * constructor) -- otherwise, embedding this diagram into a panel much smaller
	 * or larger than {@link #DEFAULT_WORLD_WIDTH}/{@link #DEFAULT_WORLD_HEIGHT}
	 * silently scatters every node's target position outside the visible viewport.
	 * Calling this method opts out of that auto-fit permanently, for a caller that
	 * wants a fixed world size regardless of the component's pixel size.
	 */
	public void setWorldSize(double worldWidth, double worldHeight) {
		worldSizeExplicitlySet = true;
		setWorldSizeInternal(worldWidth, worldHeight);
	}

	private void setWorldSizeInternal(double worldWidth, double worldHeight) {
		invalidateQualityAssessment();
		this.worldWidth = worldWidth;
		this.worldHeight = worldHeight;
		refreshTargetPositions();
		shapeBoundsBorderRepulsionForce.setBorder(borderRectangle());
		pairwiseRepulsionForce
				.setRepulsionDistance(Math.min(worldWidth, worldHeight) * PAIRWISE_REPULSION_DISTANCE_RATIO);
		pairwiseRepulsionForce.precomputeNeighborDensity(getLayoutObjects());

		if (edgeDrawer instanceof CurvedArrowEdgeDrawer<T> curvedArrowEdgeDrawer)
			curvedArrowEdgeDrawer.setReferenceSize(Math.min(worldWidth, worldHeight));
	}

	private Rectangle2D borderRectangle() {
		double marginX = worldWidth * BORDER_MARGIN_RATIO;
		double marginY = worldHeight * BORDER_MARGIN_RATIO;
		return new Rectangle2D.Double(marginX, marginY, worldWidth - 2 * marginX, worldHeight - 2 * marginY);
	}

	// ==================== EDGES ====================

	public boolean isDrawEdges() {
		return drawEdges;
	}

	public void setDrawEdges(boolean drawEdges) {
		this.drawEdges = drawEdges;
		repaint();
	}

	public EdgeDrawer<T> getEdgeDrawer() {
		return edgeDrawer;
	}

	public void setEdgeDrawer(EdgeDrawer<T> edgeDrawer) {
		this.edgeDrawer = Objects.requireNonNull(edgeDrawer);
		repaint();
	}

	/**
	 * How much an edge touching neither of the currently highlighted nodes (see
	 * {@link #getHighlightModel()}) is scaled down by, multiplicatively, whenever
	 * at least one node IS highlighted -- legacy's own node-link highlight
	 * behavior, where hovering a node reads as "everything else fades back" rather
	 * than the hovered node's own edges visibly growing. A value of 1.0 disables
	 * the effect entirely (every edge drawn at its normal weight regardless of
	 * highlight state).
	 */
	public void setEdgeHighlightDeemphasis(double edgeHighlightDeemphasis) {
		this.edgeHighlightDeemphasis = edgeHighlightDeemphasis;
		repaint();
	}

	/**
	 * Edge weights are cached per ordered pair rather than re-queried from
	 * {@code edgeWeightFunction} on every repaint -- needed once that function is
	 * backed by anything non-trivial (e.g. a real state-transition count over a
	 * large dataset, not a cheap lookup). Call {@link #invalidateEdgeWeights()}
	 * once the underlying data a caller's {@code edgeWeightFunction} reads has
	 * actually changed.
	 */
	private final Map<Long, Map<Long, Double>> edgeWeightCache = new java.util.HashMap<>();

	/**
	 * Clears the edge-weight cache (e.g. after the data backing
	 * {@code edgeWeightFunction} changed) and repaints.
	 */
	public void invalidateEdgeWeights() {
		invalidateQualityAssessment();
		edgeWeightCache.clear();
		rebuildEdgeAttractionForce();
		repaint();
	}

	private double getEdgeWeight(T a, long idA, T b, long idB) {
		Double cached = edgeWeightCache.computeIfAbsent(idA, k -> new java.util.HashMap<>()).get(idB);
		if (cached != null)
			return cached;

		double weight = edgeWeightFunction.applyAsDouble(a, b);
		edgeWeightCache.get(idA).put(idB, weight);
		return weight;
	}

	/**
	 * Rebuilds {@link #edgeAttractionForce}'s directed edge set from
	 * {@link #edgeWeightFunction}, same source and same ordered-pair iteration
	 * {@link #drawEdges(Graphics2D)} already uses -- called wherever the node set
	 * or the underlying edge data changes (construction,
	 * {@link #addNode}/{@link #removeNode}, {@link #invalidateEdgeWeights()}), so
	 * the force stays a directed mirror of whatever edges are actually drawn, not
	 * whatever was last known.
	 */
	private void rebuildEdgeAttractionForce() {
		if (edgeWeightFunction == null) {
			edgeAttractionForce.setDirectedWeights(Map.of());
			return;
		}

		Map<LayoutObject, Map<LayoutObject, Double>> directedWeights = new IdentityHashMap<>();
		for (Map.Entry<T, Long> entryA : nodeIds.entrySet())
			for (Map.Entry<T, Long> entryB : nodeIds.entrySet()) {
				if (entryA.getValue().equals(entryB.getValue()))
					continue;

				double weight = getEdgeWeight(entryA.getKey(), entryA.getValue(), entryB.getKey(), entryB.getValue());
				if (Double.isNaN(weight) || weight <= 0)
					continue;

				PainterLayoutObject source = getLayoutObject(entryA.getValue());
				PainterLayoutObject target = getLayoutObject(entryB.getValue());
				if (source == null || target == null)
					continue;

				directedWeights.computeIfAbsent(source, k -> new IdentityHashMap<>()).put(target, weight);
			}

		edgeAttractionForce.setDirectedWeights(directedWeights);
	}

	private void drawEdges(Graphics2D g2) {
		if (!drawEdges || edgeWeightFunction == null)
			return;

		for (Map.Entry<T, Long> entryA : nodeIds.entrySet())
			for (Map.Entry<T, Long> entryB : nodeIds.entrySet()) {
				if (entryA.getValue().equals(entryB.getValue()))
					continue;

				drawEdge(g2, entryA.getKey(), entryA.getValue(), entryB.getKey(), entryB.getValue());
			}
	}

	private void drawEdge(Graphics2D g2, T a, long idA, T b, long idB) {
		double weight = getEdgeWeight(a, idA, b, idB);
		if (Double.isNaN(weight) || weight <= 0)
			return;

		PainterLayoutObject layoutObjectA = getLayoutObject(idA);
		PainterLayoutObject layoutObjectB = getLayoutObject(idB);
		if (layoutObjectA == null || layoutObjectB == null)
			return;

		// legacy's own node-link highlight behavior: hovering a node doesn't
		// highlight its edges so much as de-emphasize every OTHER edge, so the
		// ones actually touching the hovered node stand out by contrast rather
		// than needing a highlight color/weight boost of their own
		Set<T> highlighted = highlightHandler.getHighlightModel().getSelection();
		if (!highlighted.isEmpty() && !highlighted.contains(a) && !highlighted.contains(b))
			weight *= edgeHighlightDeemphasis;

		edgeDrawer.draw(g2, a, layoutObjectA.getRectangle(), b, layoutObjectB.getRectangle(), weight, currentTheme);
	}

	// ==================== PAINTING / VIEW TRANSFORM ====================

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g;
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		// clear the full panel in screen space first -- the inherited
		// LayoutPanel.paintComponent() also clears the background, but it does so
		// through whatever transform is active on g2 at that point; since the
		// pan/zoom transform below scales g2 down, a fillRect(0, 0, getWidth(),
		// getHeight()) issued after it only covers a tiny scaled rectangle,
		// leaving the rest of the panel showing stale double-buffer content from
		// the previous frame
		g2.setColor(getBackground());
		g2.fillRect(0, 0, getWidth(), getHeight());

		AffineTransform original = g2.getTransform();
		g2.translate(panOffset.x, panOffset.y);
		g2.scale(zoomScale, zoomScale);

		// edges first, poses/nodes on top: edges drawn after node painters (the
		// previous order) routinely crossed straight through a node's own badge,
		// visibly occluding it -- a layout object is almost always the more
		// important thing to actually see clearly, so it now wins by default.
		// paintPainters(g2) directly, NOT super.paintComponent(g2): the
		// inherited LayoutPanel.paintComponent does its own background clear as
		// part of painting, which would silently erase the edges just drawn --
		// this panel's own explicit fillRect above already handles backgrounding.
		drawEdges(g2);
		paintPainters(g2);
		paintAdditional(g2);
		// javagl's own LayoutPanel.paintComponent would have called this as part
		// of its own paint flow; this class's paintComponent never calls
		// super.paintComponent(g2) (see the comment above), so without this
		// explicit call isShowForces()/setShowForces(true) toggled the flag but
		// nothing ever actually drew the force arrows -- the checkbox silently
		// did nothing, not "drew them somewhere invisible"
		if (isShowForces())
			paintForces(g2);

		g2.setTransform(original);
		if (rectangleSelectionEnabled)
			selectionHandler.draw(g2);
		paintQualityAssessment(g2);
	}

	/**
	 * Enables a live readout of displayed node geometry. Call on the EDT.
	 * Positions, bounds, targets and cached edges are sampled once per second;
	 * expensive measurements run in the background, with one task at a time.
	 * Force-parameter changes also request an immediate refresh; changes arriving
	 * during a measurement are coalesced into one follow-up measurement.
	 * Hidden/detached diagrams do not sample. Crossings use straight segments;
	 * distances use undirected hop counts and world units, independent of zoom.
	 */
	public void setQualityAssessmentEnabled(boolean enabled) {
		qualityAssessmentEnabled = enabled;
		invalidateQualityAssessment();
		if (qualityWorker != null) {
			qualityWorker.cancel(true);
			qualityWorker = null;
		}
		if (enabled) {
			if (isDisplayable()) {
				qualityTimer.start();
				assessCurrentDiagram();
			}
		} else {
			qualityTimer.stop();
			setQualityAssessmentText(null);
		}
	}

	/**
	 * Whether live quality sampling is enabled.
	 */
	public boolean isQualityAssessmentEnabled() {
		return qualityAssessmentEnabled;
	}

	private void invalidateQualityAssessment() {
		qualityRevision++;
		forceQualityRefreshPending = false;
		previousQualityPositions = Map.of();
		previousQualitySample = 0;
		if (qualityAssessmentEnabled)
			setQualityAssessmentText(QUALITY_PENDING_TEXT);
	}

	@Override
	public void addNotify() {
		super.addNotify();
		if (qualityAssessmentEnabled)
			qualityTimer.start();
	}

	@Override
	public void removeNotify() {
		qualityTimer.stop();
		invalidateQualityAssessment();
		if (qualityWorker != null) {
			qualityWorker.cancel(true);
			qualityWorker = null;
		}
		super.removeNotify();
	}

	private void requestForceQualityRefresh() {
		if (!javax.swing.SwingUtilities.isEventDispatchThread()) {
			javax.swing.SwingUtilities.invokeLater(this::requestForceQualityRefresh);
			return;
		}
		if (!qualityAssessmentEnabled)
			return;
		forceQualityRefreshPending = true;
		if (forceQualityRefreshQueued)
			return;
		forceQualityRefreshQueued = true;
		javax.swing.SwingUtilities.invokeLater(() -> {
			forceQualityRefreshQueued = false;
			assessCurrentDiagram();
		});
	}

	private void assessCurrentDiagram() {
		if (!qualityAssessmentEnabled || !isShowing() || qualityWorker != null)
			return;
		forceQualityRefreshPending = false;
		int capturedRevision = qualityRevision;
		Map<String, Map<String, Double>> graph = new LinkedHashMap<>();
		Map<String, Double[]> positions = new LinkedHashMap<>();
		Map<Long, Point2D> sampledPositions = new LinkedHashMap<>();
		List<Rectangle2D> bounds = new ArrayList<>();
		double deviation = 0, movement = 0;
		int targets = 0, previous = 0;
		long sampledAt = System.nanoTime();
		for (var entry : nodeIds.entrySet()) {
			var object = getLayoutObject(entry.getValue());
			Point2D point = object == null ? null : object.getPosition();
			Rectangle2D rectangle = object == null ? null : object.getRectangle();
			if (point == null || rectangle == null || !Double.isFinite(point.getX())
					|| !Double.isFinite(point.getY())) {
				setQualityAssessmentText(QUALITY_PENDING_TEXT);
				return;
			}
			Point2D copy = new Point2D.Double(point.getX(), point.getY());
			String name = entry.getValue().toString();
			graph.put(name, new LinkedHashMap<>());
			positions.put(name, new Double[] { copy.getX(), copy.getY() });
			bounds.add((Rectangle2D) rectangle.clone());
			sampledPositions.put(entry.getValue(), copy);
			Point2D target = targetPositionProvider.apply(entry.getKey());
			if (target != null && Double.isFinite(target.getX()) && Double.isFinite(target.getY())) {
				deviation += copy.distance(target.getX() * worldWidth, target.getY() * worldHeight);
				targets++;
			}
			Point2D old = previousQualityPositions.get(entry.getValue());
			if (old != null) {
				movement += copy.distance(old);
				previous++;
			}
		}
		for (var a : nodeIds.entrySet())
			for (var b : nodeIds.entrySet()) {
				if (a.getValue().equals(b.getValue()) || edgeWeightFunction == null)
					continue;
				double weight = getEdgeWeight(a.getKey(), a.getValue(), b.getKey(), b.getValue());
				if (Double.isFinite(weight) && weight > 0) {
					graph.get(a.getValue().toString()).put(b.getValue().toString(), 1.0);
					graph.get(b.getValue().toString()).put(a.getValue().toString(), 1.0);
				}
			}
		double elapsed = (sampledAt - previousQualitySample) / 1e9;
		QualitySnapshot snapshot = new QualitySnapshot(graph, positions, bounds,
				targets == 0 ? Double.NaN : deviation / targets,
				previousQualitySample == 0 || previous == 0 || elapsed <= 0 ? Double.NaN
						: movement / previous / elapsed);
		previousQualityPositions = sampledPositions;
		previousQualitySample = sampledAt;
		qualityWorker = new SwingWorker<>() {
			@Override
			protected String doInBackground() {
				return measureQuality(snapshot);
			}

			@Override
			protected void done() {
				if (qualityWorker != this)
					return;
				qualityWorker = null;
				if (isCancelled() || !qualityAssessmentEnabled || capturedRevision != qualityRevision) {
					if (forceQualityRefreshPending)
						requestForceQualityRefresh();
					return;
				}
				try {
					setQualityAssessmentText(get());
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				} catch (java.util.concurrent.ExecutionException exception) {
					setQualityAssessmentText(QUALITY_PENDING_TEXT);
					java.util.logging.Logger.getLogger(NodeLinkDiagram.class.getName()).log(
							java.util.logging.Level.WARNING, "Could not assess current diagram", exception.getCause());
				} finally {
					if (forceQualityRefreshPending)
						requestForceQualityRefresh();
				}
			}
		};
		qualityWorker.execute();
	}

	static record QualitySnapshot(Map<String, Map<String, Double>> graph, Map<String, Double[]> positions,
			List<Rectangle2D> bounds, double targetDeviation, double movement) {
	}

	static String measureQuality(QualitySnapshot snapshot) {
		var quality = GraphLayoutQualityTools.assess(snapshot.graph(), snapshot.positions(), EdgeLengths.UNWEIGHTED);
		long overlaps = 0;
		for (int i = 0; i < snapshot.bounds().size(); i++) {
			if (Thread.currentThread().isInterrupted())
				throw new java.util.concurrent.CancellationException();
			for (int j = i + 1; j < snapshot.bounds().size(); j++)
				if (snapshot.bounds().get(i).intersects(snapshot.bounds().get(j)))
					overlaps++;
		}
		int edges = snapshot.graph().values().stream().mapToInt(Map::size).sum() / 2;
		return qualityReadout(Integer.toString(snapshot.positions().size()), Integer.toString(edges),
				qualityValue(quality.graphDistanceCorrelation(), 3), Long.toString(overlaps),
				Long.toString(quality.crossings()), qualityValue(snapshot.targetDeviation(), 1),
				qualityValue(snapshot.movement(), 1));
	}

	private static String qualityReadout(String... values) {
		StringBuilder text = new StringBuilder("Graph layout quality");
		for (int i = 0; i < QUALITY_CRITERIA.length; i++)
			text.append('\n').append(QUALITY_CRITERIA[i]).append(": ").append(values[i]);
		return text.toString();
	}

	private static String qualityValue(double value, int decimals) {
		return Double.isFinite(value) ? String.format(Locale.ROOT, "%." + decimals + "f", value).trim() : "NA";
	}

	/**
	 * Sets a multiline quality readout in the upper-right corner, in screen space.
	 * Null or empty text hides it. The caller computes the metrics and updates this
	 * text on the EDT; painting performs no quality calculations. The first line is
	 * a heading. Remaining colon-separated lines form two columns: right-aligned
	 * values followed by left-aligned criteria. Units belong to the criterion text,
	 * leaving values purely numeric or NA.
	 */
	public void setQualityAssessmentText(String text) {
		qualityAssessmentText = text;
		repaint();
	}

	/**
	 * Returns the current quality readout, or null when none has been supplied.
	 */
	public String getQualityAssessmentText() {
		return qualityAssessmentText;
	}

	private void paintQualityAssessment(Graphics2D graphics) {
		if (qualityAssessmentText == null || qualityAssessmentText.isEmpty())
			return;
		Graphics2D g2 = (Graphics2D) graphics.create();
		try {
			var baseFont = currentTheme.getBaseFont();
			var font = baseFont.deriveFont(Math.max(9f, baseFont.getSize2D() - 2f));
			g2.setFont(font);
			var metrics = g2.getFontMetrics();
			String[] lines = qualityAssessmentText.split("\\n");
			String[][] rows = new String[Math.max(0, lines.length - 1)][2];
			int labelWidth = 0, valueWidth = metrics.stringWidth("-00000.000");
			for (int i = 1; i < lines.length; i++) {
				int separator = lines[i].indexOf(':');
				rows[i - 1][0] = separator < 0 ? lines[i] : lines[i].substring(0, separator).trim();
				rows[i - 1][1] = separator < 0 ? "" : lines[i].substring(separator + 1).trim();
				labelWidth = Math.max(labelWidth, metrics.stringWidth(rows[i - 1][0]));
				valueWidth = Math.max(valueWidth, metrics.stringWidth(rows[i - 1][1]));
			}
			var headingFont = font.deriveFont(java.awt.Font.BOLD);
			int padding = 0, gap = 14, rowHeight = metrics.getHeight() + 3;
			labelWidth = Math.max(labelWidth, g2.getFontMetrics(headingFont).stringWidth(lines[0]));
			String legend = "\u2191\u2193 high / low is good";
			labelWidth = Math.max(labelWidth, metrics.stringWidth(legend));
			int width = labelWidth + gap + valueWidth;
			int x = Math.max(0, getWidth() - width), y = 0;
			g2.setColor(currentTheme.getSecondaryFontColor());
			g2.setFont(headingFont);
			g2.drawString(lines[0], x + padding + valueWidth + gap, y + padding + metrics.getAscent());
			g2.setFont(font);
			g2.drawString(legend, x + padding + valueWidth + gap,
					y + padding + metrics.getHeight() + 2 + metrics.getAscent());
			int valueRight = x + padding + valueWidth;
			int sectionGap = 5, groupGap = 0;
			int firstRowBaseline = y + padding + metrics.getHeight() + 2 + metrics.getAscent() + rowHeight + sectionGap;
			for (int i = 0; i < rows.length; i++) {
				if (i > 0 && rows[i][0].startsWith("\u2193") && rows[i - 1][0].startsWith("\u2191")) groupGap = sectionGap;
				int baseline = firstRowBaseline + i * rowHeight + groupGap;
				g2.drawString(rows[i][1], valueRight - metrics.stringWidth(rows[i][1]), baseline);
				g2.drawString(rows[i][0], valueRight + gap, baseline);
			}
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Extension point for subclasses that need to draw more than painters and edges
	 * in world space (e.g. cluster outlines/centroid edges) -- called after
	 * painters/edges, still inside the pan/zoom transform so additional drawing
	 * stays aligned with node positions. Empty by default.
	 */
	protected void paintAdditional(Graphics2D g2) {
	}

	/**
	 * Draws each aspect's force as an arrow per node (translucent for the raw
	 * force, opaque/scaled-by-weight for the force actually applied) -- the same
	 * debug overlay javagl's own {@code LayoutPanel.paintForces} offers, toggled
	 * via {@link #setShowForces(boolean)}.
	 *
	 * <p>
	 * Overridden (rather than inherited as-is) because the base implementation
	 * scales positions/forces by {@code
	 * Math.min(getWidth(), getHeight())}, assuming a {@code [0,1]}-normalized world
	 * -- {@code NodeLinkDiagram} positions/forces are already in world units
	 * (matching node positions directly), and this method runs inside the pan/zoom
	 * transform already applied by {@link #paintComponent}, so no additional
	 * scaling is needed or correct here.
	 * </p>
	 */
	@Override
	protected void paintForces(Graphics2D g) {
		if (layouterData == null)
			return;

		double referenceSize = Math.min(worldWidth, worldHeight);
		ArrowCreator arrowCreator = Arrows.create().setAbsoluteHeadLength(referenceSize * ARROW_HEAD_LENGTH_RATIO)
				.setAbsoluteHeadWidth(referenceSize * ARROW_HEAD_WIDTH_RATIO);

		for (LayoutObject layoutObject : getLayoutObjects()) {
			Point2D position = layoutObject.getPosition();

			int n = 0;
			for (Aspect aspect : getAspects()) {
				AspectData aspectData = layouterData.getLayoutData(aspect);
				if (aspectData != null) {
					g.setColor(Colors.getColorWithAlpha(n, 0.25));
					Point2D force = aspectData.getForce(layoutObject);
					Point2D tip = Points.add(position, force, null);
					g.fill(arrowCreator.buildShape(position, tip, 1.0));

					g.setColor(Colors.getColor(n));
					Point2D tipScaled = Points.addScaled(position, aspectData.getWeight(), force, null);
					g.fill(arrowCreator.buildShape(position, tipScaled, 3.0));
				}
				n++;
			}
		}
	}

	private AffineTransform viewTransform() {
		AffineTransform transform = new AffineTransform();
		transform.translate(panOffset.x, panOffset.y);
		transform.scale(zoomScale, zoomScale);
		return transform;
	}

	private Point2D screenToWorld(Point screenPoint) {
		try {
			return viewTransform().inverseTransform(screenPoint, null);
		} catch (NoninvertibleTransformException e) {
			return screenPoint;
		}
	}

	/**
	 * Zooms by the given factor (>1 zooms in, <1 zooms out), centered on the given
	 * screen point.
	 */
	public void zoomBy(double factor, Point screenCenter) {
		double newScale = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoomScale * factor));
		if (newScale == zoomScale)
			return;

		Point2D worldBefore = screenToWorld(screenCenter);
		zoomScale = newScale;
		Point2D worldAfter = screenToWorld(screenCenter);

		panOffset.x += (worldAfter.getX() - worldBefore.getX()) * zoomScale;
		panOffset.y += (worldAfter.getY() - worldBefore.getY()) * zoomScale;

		repaint();
	}

	public void resetView() {
		zoomScale = 1.0;
		panOffset.setLocation(0, 0);
		repaint();
	}

	private MouseWheelListener zoomMouseWheelListener() {
		return (MouseWheelEvent e) -> {
			// without consuming, the event also reaches any ancestor JScrollPane,
			// which then scrolls its viewport at the same time this zooms --
			// visually breaking the view (scrollbar appears, content shifts)
			zoomBy(e.getWheelRotation() < 0 ? ZOOM_FACTOR : 1.0 / ZOOM_FACTOR, e.getPoint());
			e.consume();
		};
	}

	private MouseAdapter panMouseListener() {
		return new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (javax.swing.SwingUtilities.isMiddleMouseButton(e))
					lastPanPoint = e.getPoint();
				else if (javax.swing.SwingUtilities.isRightMouseButton(e) && getElementsAtPoint(e.getPoint()).isEmpty())
					// right-drag pans the view, but only when not starting on a node -- a
					// right-click ON a node is left for subclasses to interpret (e.g.
					// BinGraphCanvas uses it to filter), so panning must not hijack that
					// click just because the button happens to match
					lastPanPoint = e.getPoint();
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				lastPanPoint = null;
			}
		};
	}

	private java.awt.event.MouseMotionAdapter panMouseMotionListener() {
		return new java.awt.event.MouseMotionAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				if (lastPanPoint == null)
					return;

				panOffset.x += e.getX() - lastPanPoint.x;
				panOffset.y += e.getY() - lastPanPoint.y;
				lastPanPoint = e.getPoint();
				repaint();
			}
		};
	}

	// ==================== SELECTION ====================

	@Override
	public List<T> getElementsAtPoint(Point point) {
		Point2D worldPoint = screenToWorld(point);
		List<T> result = new ArrayList<>();
		for (Map.Entry<T, Long> entry : nodeIds.entrySet()) {
			PainterLayoutObject layoutObject = getLayoutObject(entry.getValue());
			Rectangle2D rectangle = layoutObject == null ? null : layoutObject.getRectangle();
			if (rectangle != null && rectangle.contains(worldPoint))
				result.add(entry.getKey());
		}
		return result;
	}

	@Override
	public List<T> getElementsInRectangle(RectangularShape rectangle) {
		Point2D topLeft = screenToWorld(new Point((int) rectangle.getMinX(), (int) rectangle.getMinY()));
		Point2D bottomRight = screenToWorld(new Point((int) rectangle.getMaxX(), (int) rectangle.getMaxY()));
		Rectangle2D worldRectangle = new Rectangle2D.Double(topLeft.getX(), topLeft.getY(),
				bottomRight.getX() - topLeft.getX(), bottomRight.getY() - topLeft.getY());

		List<T> result = new ArrayList<>();
		for (Map.Entry<T, Long> entry : nodeIds.entrySet()) {
			PainterLayoutObject layoutObject = getLayoutObject(entry.getValue());
			Rectangle2D nodeRectangle = layoutObject == null ? null : layoutObject.getRectangle();
			if (nodeRectangle != null && nodeRectangle.intersects(worldRectangle))
				result.add(entry.getKey());
		}
		return result;
	}

	// ==================== THEME ====================

	public VisualizationTheme getCurrentTheme() {
		return currentTheme;
	}

	@Override
	public void handleThemeChange(VisualizationTheme oldTheme, VisualizationTheme newTheme) {
		this.currentTheme = newTheme;
		applyTheme(newTheme);
		repaint();
	}

	@Override
	public void applyTheme(VisualizationTheme theme) {
		setBackground(theme.getBackgroundColor());
	}

	// ==================== CLEANUP ====================

	public void dispose() {
		setQualityAssessmentEnabled(false);
		stop();
		if (themeSubscription != null)
			themeSubscription.close();
	}
}
