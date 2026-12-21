package com.github.TKnudsen.infoVis.view.panels.treemap;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.SwingUtilities;

import com.github.TKnudsen.infoVis.view.interaction.handlers.SelectionHandler;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapNode;
import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapPainter;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanel;
import com.github.TKnudsen.infoVis.view.ui.InfoVisColors;

import de.javagl.selection.SelectionModel;
import de.javagl.selection.SelectionModels;

/**
 * Self-contained treemap widget: owns a {@link TreemapPainter}, wires its
 * click/rectangle selection and the selection-visualization overlay
 * internally, and handles double-click drill-down -- the same way other
 * infoVis chart panels (e.g. {@code Histogram}, {@code ScatterPlot}) build
 * and own their painter(s) rather than leaving every caller to hand-wire a
 * painter, an {@link InfoVisChartPanel}, and a {@link SelectionHandler}
 * together themselves.
 *
 * <p>
 * Domain-specific consequences of interacting with the treemap (e.g. an
 * application also revealing the double-clicked node somewhere else in its
 * own UI) are exposed via {@link #setOnDrillDown(Consumer)} and {@link
 * #setOnDisplayRootChanged(Consumer)} rather than built in here, since this
 * panel has no knowledge of what {@code T} represents.
 *
 * <p>
 * Optional geometric zoom keeps tile layout and hierarchy scope unchanged.
 * Picking is transformed with the drawing; selection rectangles and tooltips
 * remain in component coordinates. Navigating to a different node resets zoom.
 * </p>
 *
 * @param <T> the type of a leaf's underlying item, e.g. a {@code File}
 * @version 1.03
 * @since 2026
 */
public class TreemapPanel<T> extends InfoVisChartPanel {

	private static final long serialVersionUID = 1L;

	private final TreemapPainter<T> treemapPainter;
	private final SelectionHandler<TreemapNode<T>> selectionHandler;

	private TreemapNode<T> displayRoot;
	private boolean zoomEnabled;
	private double zoomFactor = 1;
	private double panX, panY;
	private Point panStart;
	private static final double MAX_ZOOM = 64;

	/** Fired whenever {@link #showNode(TreemapNode)} changes the displayed scope, for any reason (drill-down, external navigation, reset). */
	private Consumer<TreemapNode<T>> onDisplayRootChanged;

	/** Fired only when a double-click drills into a node -- not on every {@link #showNode(TreemapNode)} call, so an application can react to the user's gesture specifically (e.g. reveal it elsewhere) without that reaction re-firing on every programmatic navigation. */
	private Consumer<TreemapNode<T>> onDrillDown;

	public TreemapPanel(TreemapNode<T> root) {
		super();

		treemapPainter = new TreemapPainter<>(root);
		treemapPainter.setHighlightColor(InfoVisColors.SELECTION_COLOR);
		displayRoot = root;

		SelectionModel<TreemapNode<T>> selectionModel = SelectionModels.create();
		selectionHandler = new SelectionHandler<>(selectionModel);
		selectionHandler.attachTo(this);
		selectionHandler.setClickSelection(treemapPainter);
		selectionHandler.setRectangleSelection(treemapPainter);

		treemapPainter.setSelectedFunction(new Function<TreemapNode<T>, Boolean>() {
			@Override
			public Boolean apply(TreemapNode<T> t) {
				return selectionHandler.getSelectionModel().isSelected(t);
			}
		});

		addChartPainter(treemapPainter);
		addChartPainter(new ChartPainter() {
			@Override
			public void draw(Graphics2D g2) {
				selectionHandler.draw(g2);
			}
		});

		// TreemapPainter implements ITooltip; setShowingTooltips(true) is what
		// actually wires mouse-move detection to it (creates/attaches a
		// TooltipHandler internally) -- without this call tiles never show a
		// tooltip despite the painter itself supporting one
		setShowingTooltips(true);

		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(e))
					return;

				List<TreemapNode<T>> hit = treemapPainter.getElementsAtPoint(e.getPoint());
				if (hit.isEmpty() || hit.get(0).isLeaf())
					return;

				TreemapNode<T> target = hit.get(0);
				showNode(target);
				if (onDrillDown != null)
					onDrillDown.accept(target);
			}
		});
		addMouseWheelListener(event -> {
			if (!zoomEnabled || treemapPainter.getRectangle() == null
					|| !treemapPainter.getRectangle().contains(event.getPoint())) return;
			double factor = Math.pow(1.15, -event.getPreciseWheelRotation());
			if (event.getPreciseWheelRotation() > 0 && zoomFactor == 1 && canGoUp())
				zoomOutToParent(factor, event.getPoint());
			else
				zoomAt(factor, event.getPoint());
			event.consume();
		});
		MouseAdapter pan = new MouseAdapter() {
			@Override public void mousePressed(MouseEvent event) {
				if (zoomEnabled && (SwingUtilities.isMiddleMouseButton(event)
						|| SwingUtilities.isRightMouseButton(event))) panStart = event.getPoint();
			}
			@Override public void mouseDragged(MouseEvent event) {
				if (panStart == null || (event.getModifiersEx()
						& (MouseEvent.BUTTON2_DOWN_MASK | MouseEvent.BUTTON3_DOWN_MASK)) == 0) return;
				panX += event.getX() - panStart.x;
				panY += event.getY() - panStart.y;
				panStart = event.getPoint();
				applyViewport();
			}
			@Override public void mouseReleased(MouseEvent event) {
				if (SwingUtilities.isMiddleMouseButton(event) || SwingUtilities.isRightMouseButton(event))
					panStart = null;
			}
		};
		addMouseListener(pan);
		addMouseMotionListener(pan);
		addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override public void componentResized(java.awt.event.ComponentEvent event) { applyViewport(); }
		});

	}

	/**
	 * Enables wheel zoom and right- or middle-button drag panning. Wheel zoom-out
	 * at minimum magnification reveals the parent hierarchy level. Disabled by default to retain
	 * existing embedding behavior. Disabling restores the full view. Call on EDT.
	 */
	public void setZoomEnabled(boolean enabled) {
		zoomEnabled = enabled;
		if (!enabled) resetZoom();
	}

	public boolean isZoomEnabled() { return zoomEnabled; }

	/** @return the magnification, between 1 and 64 */
	public double getZoomFactor() { return zoomFactor; }

	/**
	 * Magnifies around the given component-coordinate anchor without relayouting
	 * tiles. Clamps the view so it covers its viewport. Call on EDT.
	 *
	 * @param factor positive finite relative magnification
	 * @param anchor mouse/anchor position in component coordinates
	 */
	public void zoomAt(double factor, Point2D anchor) {
		if (!Double.isFinite(factor) || factor <= 0 || anchor == null
				|| !Double.isFinite(anchor.getX()) || !Double.isFinite(anchor.getY()))
			throw new IllegalArgumentException("Zoom requires a finite positive factor and anchor");
		Rectangle2D viewport = treemapPainter.getRectangle();
		if (!zoomEnabled || viewport == null || !viewport.contains(anchor)) return;
		double old = zoomFactor;
		zoomFactor = Math.max(1, Math.min(MAX_ZOOM, old * factor));
		double ratio = zoomFactor / old;
		panX = anchor.getX() - (anchor.getX() - panX) * ratio;
		panY = anchor.getY() - (anchor.getY() - panY) * ratio;
		applyViewport();
		firePropertyChange("zoomFactor", old, zoomFactor);
	}


	/** Reveals parent context while keeping the former scope near the cursor. */
	private void zoomOutToParent(double factor, Point2D anchor) {
		TreemapNode<T> previousRoot = displayRoot;
		Rectangle2D previousBounds = previousRoot.getBounds();
		double relativeX = previousBounds == null || previousBounds.getWidth() <= 0 ? 0.5
				: (anchor.getX() - previousBounds.getX()) / previousBounds.getWidth();
		double relativeY = previousBounds == null || previousBounds.getHeight() <= 0 ? 0.5
				: (anchor.getY() - previousBounds.getY()) / previousBounds.getHeight();
		showNode(previousRoot.getParent());
		Rectangle2D viewport = treemapPainter.getRectangle();
		Rectangle2D bounds = previousRoot.getBounds();
		if (viewport == null || bounds == null || bounds.isEmpty()) return;
		// Frame the former region in its new layout, then expose surrounding context.
		double fit = Math.min(viewport.getWidth() / bounds.getWidth(), viewport.getHeight() / bounds.getHeight());
		double old = zoomFactor;
		zoomFactor = Math.max(1, Math.min(MAX_ZOOM, fit * factor));
		panX = anchor.getX() - zoomFactor * (bounds.getX() + relativeX * bounds.getWidth());
		panY = anchor.getY() - zoomFactor * (bounds.getY() + relativeY * bounds.getHeight());
		applyViewport();
		firePropertyChange("zoomFactor", old, zoomFactor);
	}

	/** Restores the full view without changing the displayed hierarchy scope. */
	public void resetZoom() {
		double old = zoomFactor;
		zoomFactor = 1;
		panX = panY = 0;
		panStart = null;
		applyViewport();
		firePropertyChange("zoomFactor", old, zoomFactor);
	}

	private void applyViewport() {
		Rectangle2D viewport = treemapPainter.getRectangle();
		if (viewport != null) {
			panX = Math.max(viewport.getMaxX() * (1 - zoomFactor), Math.min(viewport.getMinX() * (1 - zoomFactor), panX));
			panY = Math.max(viewport.getMaxY() * (1 - zoomFactor), Math.min(viewport.getMinY() * (1 - zoomFactor), panY));
		}
		treemapPainter.setViewTransform(new AffineTransform(zoomFactor, 0, 0, zoomFactor, panX, panY));
		setToolTipPainter(null);
		repaint();
	}

	public TreemapPainter<T> getTreemapPainter() {
		return treemapPainter;
	}

	public SelectionModel<TreemapNode<T>> getSelectionModel() {
		return selectionHandler.getSelectionModel();
	}

	public void setFillColorFunction(Function<? super TreemapNode<T>, Color> fillColorFunction) {
		treemapPainter.setFillColorFunction(fillColorFunction);
	}

	public void setLineColor(Color lineColor) {
		treemapPainter.setLineColor(lineColor);
	}

	public void setHighlightColor(Color highlightColor) {
		treemapPainter.setHighlightColor(highlightColor);
	}

	public void setOnDisplayRootChanged(Consumer<TreemapNode<T>> onDisplayRootChanged) {
		this.onDisplayRootChanged = onDisplayRootChanged;
	}

	public void setOnDrillDown(Consumer<TreemapNode<T>> onDrillDown) {
		this.onDrillDown = onDrillDown;
	}

	/** @return the node the treemap currently fills its canvas with -- the whole tree, or wherever navigation last landed. */
	public TreemapNode<T> getDisplayRoot() {
		return displayRoot;
	}

	/** @return whether {@link #goUp()} would do anything -- {@link #getDisplayRoot()} isn't the tree's actual root. */
	public boolean canGoUp() {
		return displayRoot != null && displayRoot.getParent() != null;
	}

	/** Navigates to {@link #getDisplayRoot()}'s parent, if any. */
	public void goUp() {
		if (canGoUp())
			showNode(displayRoot.getParent());
	}

	/**
	 * Switches the displayed scope to {@code node} (e.g. drilling into a
	 * folder, resetting to the full tree, or following external navigation
	 * elsewhere in the application), relayouting it to fill the current
	 * canvas, and firing {@link #setOnDisplayRootChanged(Consumer)}.
	 */
	public void showNode(TreemapNode<T> node) {
		if (node == null)
			return;

		if (node != displayRoot) resetZoom();
		displayRoot = node;
		treemapPainter.setRoot(node);
		if (treemapPainter.getRectangle() != null)
			treemapPainter.setRectangle(treemapPainter.getRectangle());

		repaint();

		if (onDisplayRootChanged != null)
			onDisplayRootChanged.accept(node);
	}
}
