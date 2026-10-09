package com.github.TKnudsen.infoVis.view.panels.buttons;

import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.ButtonPainter;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanel;
import com.github.TKnudsen.infoVis.view.panels.InfoVisChartPanels;

/**
 * Square button painted in the upper right corner of an
 * {@link InfoVisChartPanel}. Buttons are placed right to left in the order they
 * were added. Mouse events are offered to the buttons by the panel before the
 * chart handles them. A hover-only button is drawn only while the pointer is
 * over its panel. Created via {@link InfoVisChartPanels}.
 *
 * @version 1.0
 */
public class ChartButton extends ChartPainter {

	private static final int MARGIN = 4;
	private static final int GAP = 4;

	private final InfoVisChartPanel host;
	private final ButtonPainter painter;
	private int size;
	private boolean hoverOnly;
	private final Runnable onClick;
	private boolean hostHovered = false;
	private boolean noRoomReported = false;

	public ChartButton(InfoVisChartPanel host, ButtonPainter painter, int size, boolean hoverOnly, Runnable onClick) {
		this.host = host;
		this.painter = painter;
		this.size = size;
		this.hoverOnly = hoverOnly;
		this.onClick = onClick;
	}

	/**
	 * Slot of this button, or null if the panel has no room for it.
	 */
	private Rectangle2D.Double bounds() {
		int index = host.getChartPainters(ChartButton.class).indexOf(this);
		double x = host.getWidth() - MARGIN - (index + 1) * size - index * GAP;
		return x < MARGIN ? null : new Rectangle2D.Double(x, MARGIN, size, size);
	}

	private boolean hit(Point2D point) {
		Rectangle2D bounds = bounds();
		return bounds != null && bounds.contains(point);
	}

	/**
	 * Handles a mouse event if it hits this button, or tracks the pointer for
	 * hover-only buttons.
	 *
	 * @return true if the event was consumed by this button
	 */
	public boolean handle(MouseEvent e) {
		boolean hit = hit(e.getPoint());
		switch (e.getID()) {
		case MouseEvent.MOUSE_ENTERED:
			setHostHovered(true);
			return false;
		case MouseEvent.MOUSE_MOVED:
			updateFocus(hit);
			return hit;
		case MouseEvent.MOUSE_EXITED:
			setHostHovered(false);
			updateFocus(false);
			return false;
		case MouseEvent.MOUSE_CLICKED:
			if (hit && onClick != null)
				onClick.run();
			return hit;
		default:
			return false;
		}
	}

	private void setHostHovered(boolean hovered) {
		if (hoverOnly && hostHovered != hovered) {
			hostHovered = hovered;
			host.repaint();
		}
	}

	private void updateFocus(boolean focused) {
		if (painter.isFocused() != focused) {
			painter.setFocused(focused);
			host.repaint();
		}
	}

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);
		boolean noRoom = bounds() == null;
		if (noRoom && !noRoomReported)
			System.out.println("ChartButton: no room in panel of width " + host.getWidth() + ", button not shown");
		noRoomReported = noRoom;
	}

	@Override
	public void draw(Graphics2D g2) {
		if (hoverOnly && !hostHovered)
			return;
		Rectangle2D bounds = bounds();
		if (bounds == null)
			return;
		painter.setRectangle(bounds);
		painter.draw(g2);
	}

	public ButtonPainter getPainter() {
		return painter;
	}

	public void setHoverOnly(boolean hoverOnly) {
		this.hoverOnly = hoverOnly;
		host.repaint();
	}

	/** Lets a caller rescale buttons relative to its own size (e.g. on resize), since the panel's size isn't known yet at construction. */
	public void setSize(int size) {
		this.size = size;
		host.repaint();
	}

	public int getSize() {
		return size;
	}

	@Override
	public void setBackgroundPaint(Paint backgroundPaint) {
		if (painter != null)
			painter.setBackgroundPaint(backgroundPaint);
	}

	@Override
	public void setDrawOutline(boolean drawOutline) {
		if (painter != null)
			painter.setDrawOutline(drawOutline);
	}

	/**
	 * Removes the button from its panel.
	 */
	public void remove() {
		host.removeChartPainter(this);
		host.repaint();
	}
}
