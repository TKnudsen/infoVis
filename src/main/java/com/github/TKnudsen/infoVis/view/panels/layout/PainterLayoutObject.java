package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Objects;
import java.util.logging.Logger;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;

import de.javagl.layoutanalyzer.objects.BaseLayoutObject;

/**
 * Binds a {@link ChartPainter} to a {@link BaseLayoutObject} for use with
 * {@code de.javagl.layoutanalyzer}'s force-directed layout engine. Keeps
 * position, shape, and the painter's rectangle synchronized: moving the object
 * (via {@link #setPosition}) re-centers its shape and the painter's rectangle
 * on the new position without changing their size; changing the shape (via
 * {@link #setShape}) re-centers the painter's rectangle on the (unchanged)
 * position.
 *
 * <p>
 * Not thread-safe; synchronize externally if used from multiple threads.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class PainterLayoutObject extends BaseLayoutObject {

	private static final Logger LOGGER = Logger.getLogger(PainterLayoutObject.class.getName());

	private ChartPainter painter;

	public PainterLayoutObject(ChartPainter painter) {
		super();
		this.painter = Objects.requireNonNull(painter, "painter must not be null");
	}

	public PainterLayoutObject(String label, ChartPainter painter) {
		super(label);
		this.painter = Objects.requireNonNull(painter, "painter must not be null");
	}

	@Override
	public Point2D getPosition() {
		return super.getPosition();
	}

	/**
	 * @return the painter's rectangle, or null if the shape/position are not yet
	 *         set
	 */
	public Rectangle2D getRectangle() {
		return painter.getRectangle();
	}

	public ChartPainter getPainter() {
		return painter;
	}

	/**
	 * Replaces the painter and re-derives its rectangle from the current
	 * shape/position.
	 */
	public void setPainter(ChartPainter painter) {
		this.painter = Objects.requireNonNull(painter, "painter must not be null");
		refreshRectangle();
	}

	@Override
	public void setPosition(double x, double y) {
		Point2D current = super.getPosition();
		if (current != null && current.getX() == x && current.getY() == y)
			return;

		super.setPosition(x, y);
		refreshShape();
		refreshRectangle();
	}

	@Override
	public void setPosition(Point2D position) {
		Objects.requireNonNull(position, "position must not be null");
		setPosition(position.getX(), position.getY());
	}

	@Override
	public Shape getShape() {
		Shape shape = super.getShape();
		return shape != null ? shape : new Rectangle2D.Double(0, 0, 0, 0);
	}

	@Override
	public void setShape(Shape shape) {
		if (shape == null) {
			LOGGER.warning("setShape called with a null shape");
			super.setShape(null);
			refreshRectangle();
			return;
		}

		Rectangle2D bounds = shape.getBounds2D();
		double width = bounds.getWidth();
		double height = bounds.getHeight();
		// store the shape relative to the origin -- getShapeBounds() (the
		// LayoutObject interface's default method, used by every shape-bounds
		// force) translates it by the current position itself, so baking
		// position into the stored shape here would double-count the offset
		super.setShape(new Rectangle2D.Double(-width * 0.5, -height * 0.5, width, height));

		refreshRectangle();
	}

	/**
	 * Re-centers the painter's rectangle on the current position, keeping the
	 * current shape's size.
	 */
	private void refreshRectangle() {
		Point2D position = super.getPosition();
		if (position == null)
			return;

		Rectangle2D bounds = getShape().getBounds2D();
		double width = bounds.getWidth();
		double height = bounds.getHeight();

		painter.setRectangle(
				new Rectangle2D.Double(position.getX() - width * 0.5, position.getY() - height * 0.5, width, height));
	}

	/**
	 * Re-centers the (position-independent) shape on the origin, keeping its
	 * size unchanged -- see {@link #setShape(Shape)} for why it must stay
	 * relative to the origin rather than the current position.
	 */
	private void refreshShape() {
		Rectangle2D bounds = getShape().getBounds2D();
		double width = bounds.getWidth();
		double height = bounds.getHeight();

		super.setShape(new Rectangle2D.Double(-width * 0.5, -height * 0.5, width, height));
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (!super.equals(obj) || getClass() != obj.getClass())
			return false;
		return Objects.equals(painter, ((PainterLayoutObject) obj).painter);
	}

	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), painter);
	}

	@Override
	public String toString() {
		Point2D pos = super.getPosition();
		return "PainterLayoutObject[label=" + getLabel() + ", pos=" + pos + ", rect=" + getRectangle() + "]";
	}
}
