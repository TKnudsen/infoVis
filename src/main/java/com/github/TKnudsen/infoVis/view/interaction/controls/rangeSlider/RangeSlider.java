package com.github.TKnudsen.infoVis.view.interaction.controls.rangeSlider;

import javax.swing.BoundedRangeModel;
import javax.swing.DefaultBoundedRangeModel;
import javax.swing.JSlider;

import com.github.TKnudsen.infoVis.view.ui.slider.BasicTwoThumbSliderUI;

/**
 * <p>
 * Selects an ordered interval using two mouse-controlled thumbs. Locks prevent
 * user interaction only; valid application updates remain possible. Invalid
 * updates throw IllegalArgumentException without modifying the previous state.
 * Swing change events report continuous adjustment and its completion through
 * getValueIsAdjusting().
 * </p>
 *
 * @version 2.0
 * @since 2026
 */
public class RangeSlider extends JSlider {

	private static final long serialVersionUID = 1L;
	private boolean lowerThumbLocked;
	private boolean upperThumbLocked;

	/**
	 * Creates a horizontal slider selecting the entire allowed range.
	 */
	public RangeSlider(int min, int max) {
		this(HORIZONTAL, min, max, min, max);
	}

	/**
	 * Creates a horizontal slider with explicit selected bounds.
	 */
	public RangeSlider(int min, int max, int low, int high) {
		this(HORIZONTAL, min, max, low, high);
	}

	/**
	 * Creates a slider with explicit orientation and selected bounds. Equal bounds
	 * are permitted; values outside the allowed range are rejected.
	 */
	public RangeSlider(int orientation, int min, int max, int low, int high) {
		super(orientation);
		setRange(min, max, low, high);
	}

	/**
	 * Installs the mouse-only two-thumb UI delegate.
	 */
	@Override
	public void updateUI() {
		BasicTwoThumbSliderUI previous = getUI() instanceof BasicTwoThumbSliderUI
				? (BasicTwoThumbSliderUI) getUI() : null;
		setUI(new BasicTwoThumbSliderUI(this));
		if (previous != null) {
			getRangeSliderUI().setFlipThumb(previous.isFlipThumb());
			getRangeSliderUI().setRangeColor(previous.getRangeColor());
		}
		updateLabelUIs();
	}

	/**
	 * Returns the delegate for configuring thumb appearance and range color.
	 */
	public BasicTwoThumbSliderUI getRangeSliderUI() {
		return (BasicTwoThumbSliderUI) getUI();
	}

	/**
	 * Installs a validated snapshot of the supplied model. Subsequent changes to
	 * the supplied model do not affect this slider.
	 */
	@Override
	public void setModel(BoundedRangeModel model) {
		if (model == null)
			throw new IllegalArgumentException("model must not be null");
		super.setModel(new IntervalModel(model.getMinimum(), model.getMaximum(),
				model.getValue(), (long) model.getValue() + model.getExtent(), model.getValueIsAdjusting()));
	}

	/**
	 * Replaces the allowed range and selection in one validated operation. Change
	 * listeners observe only the complete new state, with adjustment finished.
	 */
	public void setRange(int min, int max, int low, int high) {
		IntervalModel.validate(min, max, low, high);
		getModel().setRangeProperties(low, high - low, min, max, false);
	}

	/**
	 * Changes both selected bounds together, preserving the adjusting state.
	 */
	public void setSelectedRange(int low, int high) {
		IntervalModel.validate(getMinimum(), getMaximum(), low, high);
		getModel().setRangeProperties(low, high - low, getMinimum(), getMaximum(), getValueIsAdjusting());
	}

	/**
	 * Changes the lower bound while preserving the upper bound, regardless of locks.
	 */
	@Override
	public void setValue(int value) {
		setSelectedRange(value, getHighValue());
	}

	/**
	 * Changes the lower bound; invalid values are rejected.
	 */
	public void setLowValue(int value) {
		setValue(value);
	}

	/**
	 * Returns the upper bound of the selection.
	 */
	public int getHighValue() {
		return getValue() + getExtent();
	}

	/**
	 * Changes the upper bound while preserving the lower bound, regardless of locks.
	 */
	public void setHighValue(int value) {
		setSelectedRange(getValue(), value);
	}

	/**
	 * Returns whether the selection covers the entire allowed range.
	 */
	public boolean isInNeutralState() {
		return getValue() == getMinimum() && getHighValue() == getMaximum();
	}

	/**
	 * Returns whether the lower thumb is passive during mouse interaction.
	 */
	public boolean isLowerThumbLocked() {
		return lowerThumbLocked;
	}

	/**
	 * Makes the lower thumb passive; both thumbs may be locked simultaneously.
	 */
	public void setLowerThumbLocked(boolean locked) {
		boolean previous = lowerThumbLocked;
		lowerThumbLocked = locked;
		firePropertyChange("lowerThumbLocked", previous, locked);
		repaint();
	}

	/**
	 * Returns whether the upper thumb is passive during mouse interaction.
	 */
	public boolean isUpperThumbLocked() {
		return upperThumbLocked;
	}

	/**
	 * Makes the upper thumb passive without preventing application updates.
	 */
	public void setUpperThumbLocked(boolean locked) {
		boolean previous = upperThumbLocked;
		upperThumbLocked = locked;
		firePropertyChange("upperThumbLocked", previous, locked);
		repaint();
	}

	/**
	 * Rejects invalid model updates instead of Swing's usual silent clamping.
	 */
	private static final class IntervalModel extends DefaultBoundedRangeModel {
		private static final long serialVersionUID = 1L;

		IntervalModel(int min, int max, int low, long high, boolean adjusting) {
			validate(min, max, low, high);
			super.setRangeProperties(low, (int) (high - low), min, max, adjusting);
		}

		static void validate(int min, int max, int low, long high) {
			if (min > max || low < min || high > max || low > high || high - low > Integer.MAX_VALUE)
				throw new IllegalArgumentException("Expected min <= low <= high <= max and an int-sized extent");
		}

		@Override
		public void setRangeProperties(int value, int extent, int min, int max, boolean adjusting) {
			validate(min, max, value, (long) value + extent);
			super.setRangeProperties(value, extent, min, max, adjusting);
		}

		@Override
		public void setValue(int value) {
			long high = (long) getValue() + getExtent();
			validate(getMinimum(), getMaximum(), value, high);
			setRangeProperties(value, (int) (high - value), getMinimum(), getMaximum(), getValueIsAdjusting());
		}

		@Override
		public void setExtent(int extent) {
			setRangeProperties(getValue(), extent, getMinimum(), getMaximum(), getValueIsAdjusting());
		}

		@Override
		public void setMinimum(int min) {
			setRangeProperties(getValue(), getExtent(), min, getMaximum(), getValueIsAdjusting());
		}

		@Override
		public void setMaximum(int max) {
			setRangeProperties(getValue(), getExtent(), getMinimum(), max, getValueIsAdjusting());
		}
	}
}
