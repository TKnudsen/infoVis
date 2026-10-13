package com.github.TKnudsen.infoVis.view.painters.treemap;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.awt.geom.Point2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.RectangularShape;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.interaction.IClickSelection;
import com.github.TKnudsen.infoVis.view.interaction.IRectangleSelection;
import com.github.TKnudsen.infoVis.view.interaction.ISelectionVisualizer;
import com.github.TKnudsen.infoVis.view.interaction.ITooltip;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;
import com.github.TKnudsen.infoVis.view.tools.ColorTools;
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
 * @version 1.01
 * @since 2026
 */
public class TreemapPainter<T> extends ChartPainter implements IClickSelection<TreemapNode<T>>,
		IRectangleSelection<TreemapNode<T>>, ISelectionVisualizer<TreemapNode<T>>, ITooltip {

	private TreemapNode<T> root;

	private Color lineColor = Color.BLACK;
	private Color highlightColor = Color.ORANGE;

	private Function<? super TreemapNode<T>, Color> fillColorFunction = n -> Color.LIGHT_GRAY;
	private Function<? super TreemapNode<T>, Boolean> selectedFunction;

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

	public void setLineColor(Color lineColor) {
		this.lineColor = lineColor;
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
			graphics.transform(viewTransform);
			// Keep outlines one component pixel wide at every zoom level.
			graphics.setStroke(new BasicStroke((float) (1.0 / viewTransform.getScaleX())));
			Rectangle2D visible = inverseViewTransform.createTransformedShape(getChartRectangle()).getBounds2D();
			drawNode(graphics, root, visible);
		} finally { graphics.dispose(); }
	}

	private void drawNode(Graphics2D g2, TreemapNode<T> node, Rectangle2D visible) {
		Rectangle2D bounds = node.getBounds();
		if (bounds == null || bounds.getWidth() <= 0 || bounds.getHeight() <= 0 || !bounds.intersects(visible))
			return;

		if (node.isLeaf()) {
			Color fill = fillColorFunction == null ? Color.LIGHT_GRAY : fillColorFunction.apply(node);
			if (selectedFunction != null && Boolean.TRUE.equals(selectedFunction.apply(node)))
				fill = highlightColor;

			g2.setColor(fill);
			g2.fill(bounds);

			g2.setColor(lineColor);
			g2.draw(bounds);
		} else {
			g2.setColor(lineColor);
			g2.draw(bounds);

			for (TreemapNode<T> child : node.getChildren())
				drawNode(g2, child, visible);
		}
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

	/** Labels can run long (a full file path); shown in full up to this many characters, ellipsized beyond it. */
	private static final int TOOLTIP_MAX_CHARS = 255;

	/** Rough per-character width estimate (13pt font) for sizing the tooltip box; {@link StringPainter} truncates/fits to the real font metrics at draw time regardless, so an imprecise estimate here only affects how generously wide the box is offered, not correctness. */
	private static final double TOOLTIP_CHAR_WIDTH_ESTIMATE = 7.5;

	/** Shows the label (file/folder name) of whatever tile is under the pointer, reusing the same deepest-node lookup {@link #getElementsAtPoint(Point)} uses. */
	@Override
	public ChartPainter getTooltip(Point p) {
		if (!toolTipping || p == null || root == null)
			return null;

		List<TreemapNode<T>> matches = getElementsAtPoint(p);
		if (matches.isEmpty()) return null;
		TreemapNode<T> node = matches.get(0);

		String label = node.getLabel();
		if (label == null)
			label = "";
		if (label.length() > TOOLTIP_MAX_CHARS)
			label = label.substring(0, TOOLTIP_MAX_CHARS) + "...";

		double width = Math.max(160, label.length() * TOOLTIP_CHAR_WIDTH_ESTIMATE + 16);

		StringPainter stringPainter = new StringPainter(label);
		stringPainter.setRectangle(ToolTipTools.createToolTipRectangle(getRectangle(), p, width, 28));
		stringPainter.setBackgroundPaint(ColorTools.setAlpha(Color.DARK_GRAY, 0.75f));
		stringPainter.setFontColor(Color.WHITE);
		stringPainter.setFontSize(13);

		return stringPainter;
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
