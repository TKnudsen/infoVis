package com.github.TKnudsen.infoVis.view.painters.treemap;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RectangularShape;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.interaction.IClickSelection;
import com.github.TKnudsen.infoVis.view.interaction.IRectangleSelection;
import com.github.TKnudsen.infoVis.view.interaction.ISelectionVisualizer;
import com.github.TKnudsen.infoVis.view.interaction.ITooltip;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.tools.ToolTipTools;

/**
 * Renders a {@link TreemapNode} hierarchy (values already computed via
 * {@link TreemapValues#computeValues}, laid out on {@link #setRectangle} via
 * {@link SquarifiedTreemapLayout}) as nested, space-filling rectangles.
 *
 * <p>
 * Only leaf tiles are filled -- an internal node's rectangle is exactly the
 * union of its children's tiles, so filling it too would either be
 * redundant or hide its children, depending on draw order. Internal nodes
 * still get an outline, drawn before descending into their children (so a
 * child's own outline/fill paints on top wherever they'd otherwise
 * coincide), which is what makes the folder-level structure visible at all.
 *
 * <p>
 * Selection follows the same {@link IClickSelection}/{@link
 * IRectangleSelection}/{@link ISelectionVisualizer} contract {@link
 * com.github.TKnudsen.infoVis.view.panels.barchart.BarChartValueBased}
 * already uses, so a {@link
 * com.github.TKnudsen.infoVis.view.interaction.handlers.SelectionHandler}
 * attaches the same way. The two selection modes deliberately differ in what
 * they select: a click resolves to the single most specific node (leaf or
 * folder) under the pointer -- the natural target for a "select/drill into
 * this" action -- while a rectangle drag collects every <em>leaf</em>
 * intersecting it, mirroring how a bar chart's rectangle selection picks
 * individual bars rather than bar groups.
 *
 * @param <T> the type of a leaf's underlying item, e.g. a {@code File}
 * @version 1.09
 * @since 2026
 */
public class TreemapPainter<T> extends ChartPainter implements IClickSelection<TreemapNode<T>>,
		IRectangleSelection<TreemapNode<T>>, ISelectionVisualizer<TreemapNode<T>>, ITooltip {

	private TreemapNode<T> root;

	private Color lineColor = Color.GRAY;
	private Color viewportBackingColor = Color.GRAY;

	/**
	 * Sets the backing beneath subpixel cells, independently of the hosting
	 * panel's theme background. Null disables the backing. The default is
	 * neutral gray; panel background resets cannot overwrite this setting.
	 */
	public void setViewportBackingColor(Color color) {
		viewportBackingColor = color;
	}
	private Color[] borderColors = borderColors(Color.GRAY);

	/** Whether contour opacity follows each cell or the visible treemap as a whole. */
	public enum BorderOpacityMode { PER_CELL, GLOBAL }

	private BorderOpacityMode borderOpacityMode = BorderOpacityMode.PER_CELL;

	/** Selects the contour-density calculation; per-cell opacity is the default. */
	public void setBorderOpacityMode(BorderOpacityMode mode) {
		borderOpacityMode = java.util.Objects.requireNonNull(mode);
	}
	private Color highlightColor = Color.ORANGE;

	private Function<? super TreemapNode<T>, Color> fillColorFunction = n -> Color.LIGHT_GRAY;
	private Function<? super TreemapNode<T>, Boolean> selectedFunction;
	private Function<? super TreemapNode<T>, Boolean> highlightedFunction;
	private Color hoverColor = Color.CYAN;

	private boolean toolTipping = true;
	private AffineTransform viewTransform = new AffineTransform();
	private AffineTransform inverseViewTransform = new AffineTransform();

	public TreemapPainter(TreemapNode<T> root) {
		this.root = root;
	}

	public void setRoot(TreemapNode<T> root) {
		this.root = root;
	}

	public TreemapNode<T> getRoot() {
		return root;
	}

	/** Fill color for leaf tiles; default is a flat light gray. */
	public void setFillColorFunction(Function<? super TreemapNode<T>, Color> fillColorFunction) {
		this.fillColorFunction = fillColorFunction;
	}

	/** Independent transient hover outline; preserves tile fill and persistent selection. */
	public void setHighlightedFunction(Function<? super TreemapNode<T>, Boolean> highlightedFunction) {
		this.highlightedFunction = highlightedFunction;
	}

	public void setHoverColor(Color hoverColor) { this.hoverColor = java.util.Objects.requireNonNull(hoverColor); }

	public void setLineColor(Color lineColor) {
		this.lineColor = java.util.Objects.requireNonNull(lineColor);
		borderColors = borderColors(lineColor);
	}

	public Color getLineColor() {
		return lineColor;
	}

	public void setHighlightColor(Color highlightColor) {
		this.highlightColor = highlightColor;
	}

	public Color getHighlightColor() {
		return highlightColor;
	}

	/**
	 * Sets a positive uniform scale and translation from layout coordinates to
	 * component coordinates. Tile bounds remain unchanged; picking uses the
	 * inverse mapping and tooltips stay in component coordinates.
	 *
	 * @param transform uniform scale/translation, or null for the identity
	 * @throws IllegalArgumentException for non-finite, non-uniform or rotated transforms
	 */
	public void setViewTransform(AffineTransform transform) {
		AffineTransform next = transform == null ? new AffineTransform() : new AffineTransform(transform);
		if (!Double.isFinite(next.getScaleX()) || next.getScaleX() <= 0
				|| next.getScaleX() != next.getScaleY() || next.getShearX() != 0 || next.getShearY() != 0
				|| !Double.isFinite(next.getTranslateX()) || !Double.isFinite(next.getTranslateY()))
			throw new IllegalArgumentException("Treemap view requires finite positive uniform scale and translation");
		try {
			inverseViewTransform = next.createInverse();
			viewTransform = next;
		} catch (java.awt.geom.NoninvertibleTransformException exception) {
			throw new IllegalArgumentException("Treemap view is not invertible", exception);
		}
	}

	/** @return a defensive copy of the current layout-to-component transform */
	public AffineTransform getViewTransform() {
		return new AffineTransform(viewTransform);
	}

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);

		if (root != null && rectangle != null)
			SquarifiedTreemapLayout.layout(root, rectangle);
	}

	@Override
	public void draw(Graphics2D g2) {
		if (g2 == null || getChartRectangle() == null) return;
		super.draw(g2);
		if (root == null) return;
		Graphics2D graphics = (Graphics2D) g2.create();
		try {
			graphics.clip(getChartRectangle());
			// Backing is data-rendering context, separate from the generic UI background.
			// Fill before zoom/pan so the entire screen-space viewport is covered.
			if (viewportBackingColor != null) {
				graphics.setColor(viewportBackingColor);
				graphics.fill(getChartRectangle());
			}
			graphics.transform(viewTransform);
			// Keep outlines one component pixel wide at every zoom level.
			graphics.setStroke(new BasicStroke((float) (1.0 / viewTransform.getScaleX())));
			Rectangle2D visible = inverseViewTransform.createTransformedShape(getChartRectangle()).getBounds2D();
			int sharedAlpha = -1;
			if (borderOpacityMode == BorderOpacityMode.GLOBAL) {
				double[] areas = new double[2];
				collectVisibleAreas(root, visible, 0.5 / viewTransform.getScaleX(), areas);
				sharedAlpha = contourAlpha(areas[0] > 0 ? areas[1] / areas[0] : 0);
			}
			drawNode(graphics, root, visible, sharedAlpha);
		} finally { graphics.dispose(); }
	}

	private void drawNode(Graphics2D g2, TreemapNode<T> node, Rectangle2D visible, int sharedAlpha) {
		Rectangle2D bounds = node.getBounds();
		if (bounds == null || bounds.getWidth() <= 0 || bounds.getHeight() <= 0 || !bounds.intersects(visible))
			return;

		if (node.isLeaf()) {
			Color fill = fillColorFunction == null ? Color.LIGHT_GRAY : fillColorFunction.apply(node);
			if (selectedFunction != null && Boolean.TRUE.equals(selectedFunction.apply(node)))
				fill = highlightColor;

			g2.setColor(fill);
			g2.fill(bounds);

			drawBorder(g2, bounds, sharedAlpha);
			if (highlightedFunction != null && Boolean.TRUE.equals(highlightedFunction.apply(node))) {
				java.awt.Stroke previous = g2.getStroke();
				try {
					double inset = 1.0 / viewTransform.getScaleX();
					g2.setStroke(new BasicStroke((float) (2 * inset)));
					g2.setColor(hoverColor);
					g2.draw(new Rectangle2D.Double(bounds.getX() + inset, bounds.getY() + inset,
							Math.max(0, bounds.getWidth() - 2 * inset), Math.max(0, bounds.getHeight() - 2 * inset)));
				} finally { g2.setStroke(previous); }
			}
		} else {
			drawBorder(g2, bounds, sharedAlpha);

			for (TreemapNode<T> child : node.getChildren())
				drawNode(g2, child, visible, sharedAlpha);
		}
	}


	/**
	 * Fades ordinary contours according to the fraction of screen area left for
	 * the interior. The one-pixel stroke is centered on the boundary, consuming
	 * half a pixel on each side inside the cell. Interior shares of 10%, 50%
	 * and 90% give zero, quarter and full contour opacity respectively. The
	 * squared ramp suppresses contours more strongly in dense regions.
	 * Hover outlines and selection fills are independent of this calculation.
	 */
	private void drawBorder(Graphics2D graphics, Rectangle2D bounds, int sharedAlpha) {
		int alpha = sharedAlpha;
		if (alpha < 0) {
			double scale = viewTransform.getScaleX();
			double width = bounds.getWidth() * scale;
			double height = bounds.getHeight() * scale;
			double interiorShare = Math.max(0, 1 - 1 / width) * Math.max(0, 1 - 1 / height);
			alpha = contourAlpha(interiorShare);
		}
		if (alpha == 0) return;
		graphics.setColor(borderColors[alpha]);
		graphics.draw(bounds);
	}


	private static int contourAlpha(double interiorShare) {
		double opacity = Math.max(0, Math.min(1, (interiorShare - 0.10) / 0.80));
		return (int) Math.round(255 * opacity * opacity);
	}

	/**
	 * Sums visible leaf area and visible interior area. Leaves partition the
	 * treemap, so ancestor rectangles are excluded to avoid counting the same
	 * pixels repeatedly. Clipping also excludes borders outside the viewport.
	 * No per-cell objects are allocated in this additional traversal.
	 */
	private void collectVisibleAreas(TreemapNode<T> node, Rectangle2D visible, double inset, double[] areas) {
		Rectangle2D bounds = node.getBounds();
		if (bounds == null || bounds.isEmpty() || !bounds.intersects(visible)) return;
		if (!node.isLeaf()) {
			for (TreemapNode<T> child : node.getChildren()) collectVisibleAreas(child, visible, inset, areas);
			return;
		}
		areas[0] += intersectionArea(bounds.getMinX(), bounds.getMinY(), bounds.getMaxX(), bounds.getMaxY(), visible);
		areas[1] += intersectionArea(bounds.getMinX() + inset, bounds.getMinY() + inset,
				bounds.getMaxX() - inset, bounds.getMaxY() - inset, visible);
	}

	private static double intersectionArea(double minX, double minY, double maxX, double maxY, Rectangle2D visible) {
		return Math.max(0, Math.min(maxX, visible.getMaxX()) - Math.max(minX, visible.getMinX()))
				* Math.max(0, Math.min(maxY, visible.getMaxY()) - Math.max(minY, visible.getMinY()));
	}

	/** Cache the opacity ramp so dense treemaps do not allocate a color per cell. */
	private static Color[] borderColors(Color color) {
		Color[] colors = new Color[256];
		for (int alpha = 0; alpha < colors.length; alpha++)
			colors[alpha] = new Color(color.getRed(), color.getGreen(), color.getBlue(),
					(int) Math.round(color.getAlpha() * alpha / 255.0));
		return colors;
	}

	@Override
	public List<TreemapNode<T>> getElementsAtPoint(Point p) {
		List<TreemapNode<T>> result = new ArrayList<>();
		if (p == null || root == null || getChartRectangle() == null || !getChartRectangle().contains(p))
			return result;

		TreemapNode<T> match = findDeepestAt(root, inverseViewTransform.transform(p, null));
		if (match != null)
			result.add(match);

		return result;
	}

	/**
	 * Descends from {@code node} toward {@code p}, returning the deepest node
	 * whose bounds contain it -- the single most specific tile under the
	 * pointer, be it a leaf or a folder.
	 */
	private TreemapNode<T> findDeepestAt(TreemapNode<T> node, Point2D p) {
		if (node.getBounds() == null || !node.getBounds().contains(p))
			return null;

		for (TreemapNode<T> child : node.getChildren()) {
			TreemapNode<T> deeper = findDeepestAt(child, p);
			if (deeper != null)
				return deeper;
		}

		return node;
	}

	@Override
	public List<TreemapNode<T>> getElementsInRectangle(RectangularShape rectangle) {
		List<TreemapNode<T>> result = new ArrayList<>();
		if (rectangle == null || root == null || getChartRectangle() == null)
			return result;
		Rectangle2D screen = rectangle.getBounds2D().createIntersection(getChartRectangle());
		if (screen.isEmpty()) return result;
		Rectangle2D layout = inverseViewTransform.createTransformedShape(screen).getBounds2D();
		collectLeavesIntersecting(root, layout, result);
		return result;
	}

	private void collectLeavesIntersecting(TreemapNode<T> node, RectangularShape rectangle,
			List<TreemapNode<T>> out) {
		if (node.getBounds() == null || !rectangle.intersects(node.getBounds()))
			return;

		if (node.isLeaf())
			out.add(node);
		else
			for (TreemapNode<T> child : node.getChildren())
				collectLeavesIntersecting(child, rectangle, out);
	}

	@Override
	public void setSelectedFunction(Function<? super TreemapNode<T>, Boolean> selectedFunction) {
		this.selectedFunction = selectedFunction;
	}

	/** Shows a centered, wrapped label within the unzoomed viewport bounds. */
	@Override
	public ChartPainter getTooltip(Point p) {
		if (!toolTipping || p == null || root == null) return null;
		List<TreemapNode<T>> matches = getElementsAtPoint(p);
		if (matches.isEmpty()) return null;
		return ToolTipTools.createWrappedToolTip(getChartRectangle(), p, matches.get(0).getLabel(),
				getFont().deriveFont(13.0f));
	}

	@Override
	public boolean isToolTipping() {
		return toolTipping;
	}

	@Override
	public void setToolTipping(boolean toolTipping) {
		this.toolTipping = toolTipping;
	}
}
