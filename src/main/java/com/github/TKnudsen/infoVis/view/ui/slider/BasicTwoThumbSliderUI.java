package com.github.TKnudsen.infoVis.view.ui.slider;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;

import javax.swing.JComponent;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicSliderUI;

import com.github.TKnudsen.infoVis.view.interaction.controls.rangeSlider.RangeSlider;

/**
 * <p>
 * Mouse-only UI for ordered interval selection. Thumbs stop at each other.
 * Dragging the selected track moves unlocked bounds; each bound stops at the
 * allowed range, shrinking the interval at its edges. Locked or disabled thumbs
 * use passive colors. Swing adjusting events distinguish dragging from release.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class BasicTwoThumbSliderUI extends BasicSliderUI {

	private enum DragTarget { NONE, LOWER, UPPER, INTERVAL }

	private final Rectangle highThumb = new Rectangle();
	private DragTarget target = DragTarget.NONE;
	private int mouseOffset;
	private long previousValue;
	private boolean flipThumb;
	private Color rangeColor = Color.DARK_GRAY;

	/**
	 * Creates the delegate for a range slider using the existing Swing geometry.
	 */
	public BasicTwoThumbSliderUI(RangeSlider slider) {
		super(slider);
	}

	@Override
	protected void installKeyboardActions(JSlider slider) {
		SwingUtilities.replaceUIInputMap(slider, JComponent.WHEN_FOCUSED, null);
		SwingUtilities.replaceUIInputMap(slider, JComponent.WHEN_IN_FOCUSED_WINDOW, null);
		SwingUtilities.replaceUIInputMap(slider, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, null);
		SwingUtilities.replaceUIActionMap(slider, null);
	}

	/**
	 * Finishes an active adjustment before the delegate is replaced.
	 */
	@Override
	public void uninstallUI(JComponent component) {
		finishDrag();
		super.uninstallUI(component);
	}

	@Override
	protected Dimension getThumbSize() {
		return new Dimension(16, 16);
	}

	@Override
	protected void calculateThumbLocation() {
		placeThumb(thumbRect, slider.getValue());
		highThumb.setSize(thumbRect.getSize());
		placeThumb(highThumb, component().getHighValue());
	}

	private void placeThumb(Rectangle bounds, int value) {
		if (slider.getOrientation() == JSlider.HORIZONTAL)
			bounds.setLocation(xPositionForValue(value) - bounds.width / 2, trackRect.y);
		else
			bounds.setLocation(trackRect.x, yPositionForValue(value) - bounds.height / 2);
	}

	@Override
	public void paint(Graphics graphics, JComponent component) {
		super.paint(graphics, component);
		drawThumb(graphics, highThumb, this.component().isUpperThumbLocked());
	}

	@Override
	public void paintThumb(Graphics graphics) {
		drawThumb(graphics, thumbRect, component().isLowerThumbLocked());
	}

	private void drawThumb(Graphics graphics, Rectangle bounds, boolean locked) {
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.translate(bounds.x, bounds.y);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			Shape shape = slider.getOrientation() == JSlider.HORIZONTAL
					? Sliders.createThumbShapeHorizontal(bounds.width - 1, bounds.height - 1, flipThumb)
					: Sliders.createThumbShapeVertical(bounds.width - 1, bounds.height - 1, flipThumb);
			boolean passive = locked || !slider.isEnabled();
			Color color = passive ? UIManager.getColor("Label.disabledForeground") : slider.getForeground();
			g.setColor(color != null ? color : passive ? Color.LIGHT_GRAY : Color.DARK_GRAY);
			g.fill(shape);
			g.setColor(passive ? Color.GRAY : Color.BLACK);
			g.draw(shape);
		} finally {
			g.dispose();
		}
	}

	@Override
	public void paintTrack(Graphics graphics) {
		super.paintTrack(graphics);
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setColor(slider.isEnabled() ? rangeColor : Color.GRAY);
			g.setStroke(new BasicStroke(3));
			if (slider.getOrientation() == JSlider.HORIZONTAL)
				g.drawLine(center(thumbRect), trackRect.y + trackRect.height / 2,
						center(highThumb), trackRect.y + trackRect.height / 2);
			else
				g.drawLine(trackRect.x + trackRect.width / 2, center(thumbRect),
						trackRect.x + trackRect.width / 2, center(highThumb));
		} finally {
			g.dispose();
		}
	}

	@Override
	protected PropertyChangeListener createPropertyChangeListener(JSlider slider) {
		PropertyChangeListener base = super.createPropertyChangeListener(slider);
		return event -> {
			base.propertyChange(event);
			if (!slider.isEnabled())
				finishDrag();
			slider.repaint();
		};
	}

	@Override
	protected TrackListener createTrackListener(JSlider slider) {
		return new TrackListener() {
			@Override
			public void mousePressed(MouseEvent event) {
				if (!slider.isEnabled() || !SwingUtilities.isLeftMouseButton(event))
					return;
				calculateGeometry();
				boolean lower = thumbRect.contains(event.getPoint()) && !component().isLowerThumbLocked();
				boolean upper = highThumb.contains(event.getPoint()) && !component().isUpperThumbLocked();
				int pointer = coordinate(event);
				target = upper && (!lower || pointer >= center(highThumb)) ? DragTarget.UPPER
						: lower ? DragTarget.LOWER : DragTarget.NONE;
				if (target == DragTarget.NONE && !thumbRect.contains(event.getPoint())
						&& !highThumb.contains(event.getPoint()) && onInterval(event)
						&& !(component().isLowerThumbLocked() && component().isUpperThumbLocked()))
					target = DragTarget.INTERVAL;
				if (target != DragTarget.NONE) {
					mouseOffset = pointer - center(target == DragTarget.UPPER ? highThumb : thumbRect);
					previousValue = intervalValue(pointer);
					slider.setValueIsAdjusting(true);
				}
			}

			@Override
			public void mouseDragged(MouseEvent event) {
				if (target == DragTarget.NONE || !slider.isEnabled())
					return;
				int low = slider.getValue(), high = component().getHighValue();
				int pointer = coordinate(event);
				if (target == DragTarget.INTERVAL) {
					long current = intervalValue(pointer);
					long delta = (long) current - previousValue;
					previousValue = current;
					if (!component().isLowerThumbLocked())
						low = clamp((long) low + delta, slider.getMinimum(), component().isUpperThumbLocked() ? high : slider.getMaximum());
					if (!component().isUpperThumbLocked())
						high = clamp((long) high + delta, low, slider.getMaximum());
				} else {
					int value = snap(valueAt(pointer - mouseOffset));
					if (target == DragTarget.LOWER && !component().isLowerThumbLocked())
						low = clamp(value, slider.getMinimum(), high);
					if (target == DragTarget.UPPER && !component().isUpperThumbLocked())
						high = clamp(value, low, slider.getMaximum());
				}
				component().setSelectedRange(low, high);
			}

			@Override
			public void mouseReleased(MouseEvent event) {
				finishDrag();
			}

			@Override
			public boolean shouldScroll(int direction) {
				return false;
			}
		};
	}

	private boolean onInterval(MouseEvent event) {
		int a = center(thumbRect), b = center(highThumb), p = coordinate(event);
		return p > Math.min(a, b) && p < Math.max(a, b)
				&& (slider.getOrientation() == JSlider.HORIZONTAL
						? Math.abs(event.getY() - (trackRect.y + trackRect.height / 2)) <= 8
						: Math.abs(event.getX() - (trackRect.x + trackRect.width / 2)) <= 8);
	}

	private int coordinate(MouseEvent event) {
		return slider.getOrientation() == JSlider.HORIZONTAL ? event.getX() : event.getY();
	}

	private int center(Rectangle bounds) {
		return slider.getOrientation() == JSlider.HORIZONTAL
				? bounds.x + bounds.width / 2 : bounds.y + bounds.height / 2;
	}

	private int valueAt(int position) {
		return slider.getOrientation() == JSlider.HORIZONTAL
				? valueForXPosition(position) : valueForYPosition(position);
	}

	private long intervalValue(int position) {
		int start = slider.getOrientation() == JSlider.HORIZONTAL
				? xPositionForValue(slider.getMinimum()) : yPositionForValue(slider.getMinimum());
		int end = slider.getOrientation() == JSlider.HORIZONTAL
				? xPositionForValue(slider.getMaximum()) : yPositionForValue(slider.getMaximum());
		long value = start == end ? slider.getMinimum() : Math.round(slider.getMinimum()
				+ ((double) position - start) / ((double) end - start)
				* ((double) slider.getMaximum() - slider.getMinimum()));
		int spacing = slider.getMinorTickSpacing() > 0 ? slider.getMinorTickSpacing() : slider.getMajorTickSpacing();
		return slider.getSnapToTicks() && spacing > 0
				? slider.getMinimum() + Math.round(((double) value - slider.getMinimum()) / spacing) * spacing : value;
	}

	private int snap(int value) {
		int spacing = slider.getMinorTickSpacing() > 0 ? slider.getMinorTickSpacing() : slider.getMajorTickSpacing();
		if (!slider.getSnapToTicks() || spacing <= 0)
			return value;
		long ticks = Math.round(((double) value - slider.getMinimum()) / spacing);
		return clamp(slider.getMinimum() + ticks * spacing, slider.getMinimum(), slider.getMaximum());
	}

	private static int clamp(long value, int min, int max) {
		return (int) Math.max(min, Math.min(max, value));
	}

	private RangeSlider component() {
		return (RangeSlider) slider;
	}

	private void finishDrag() {
		if (target != DragTarget.NONE) {
			target = DragTarget.NONE;
			slider.setValueIsAdjusting(false);
		}
	}

	/**
	 * Returns whether the framework thumb shapes are flipped.
	 */
	public boolean isFlipThumb() {
		return flipThumb;
	}

	/**
	 * Changes thumb shape direction and repaints the slider.
	 */
	public void setFlipThumb(boolean flipped) {
		flipThumb = flipped;
		slider.repaint();
	}

	/**
	 * Returns the selected track color.
	 */
	public Color getRangeColor() {
		return rangeColor;
	}

	/**
	 * Sets the selected track color; null is rejected.
	 */
	public void setRangeColor(Color color) {
		if (color == null)
			throw new IllegalArgumentException("range color must not be null");
		rangeColor = color;
		slider.repaint();
	}
}
