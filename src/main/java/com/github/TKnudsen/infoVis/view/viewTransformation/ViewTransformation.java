package com.github.TKnudsen.infoVis.view.viewTransformation;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReductionPipeline;

/**
 * <p>
 * Base class mapping data items to 2D screen position (via a
 * {@link DimensionalityReductionPipeline}) and to color, caching computed
 * colors since some color maps are expensive.
 * </p>
 *
 * @version 1.0
 */
public abstract class ViewTransformation<T> {

	public enum DimRed {
		PCA, MDS, tSNE
	};

	private DimRed dimRed = DimRed.PCA;

	private final Function<Float, Color> colorMapping;

	private final BiFunction<Float, Float, Color> colorMapping2D;

	protected DimensionalityReductionPipeline<T> dimensionalityReductionPipeline;

	/**
	 * some 2D color maps are expensive to compute
	 */
	protected Map<T, Color> colorLookup = new HashMap<T, Color>();

	/**
	 * Listeners notified after the dimensionality-reduction method (and thus the
	 * embedding and the derived colors) has changed, so every view bound to this
	 * transformation can refresh. Kept as plain {@link Runnable}s so any view can
	 * register a refresh action without a dedicated listener type.
	 */
	private final List<Runnable> dimRedChangeListeners = new ArrayList<Runnable>();

	public ViewTransformation(Function<Float, Color> colorMapping, BiFunction<Float, Float, Color> colorMapping2D) {
		this.colorMapping = colorMapping;
		this.colorMapping2D = colorMapping2D;
	}

	public Double mapToXPosition(T primaryKey) {
		if (getDimensionalityReductionPipeline() != null)
			return getDimensionalityReductionPipeline().getLowDimRelativeWorldCoordinates(primaryKey, 0);

		return 0.0;
	}

	public Double mapToYPosition(T primaryKey) {
		if (getDimensionalityReductionPipeline() != null)
			return getDimensionalityReductionPipeline().getLowDimRelativeWorldCoordinates(primaryKey, 1);

		return 0.0;
	}

	public abstract Color mapToColor(T scoringObject);

	public DimensionalityReductionPipeline<T> getDimensionalityReductionPipeline() {
		if (dimensionalityReductionPipeline == null)
			refreshDimensionalityReductionPipeline();

		return dimensionalityReductionPipeline;
	}

	protected abstract void refreshDimensionalityReductionPipeline();

	protected Color colorMapping1D(float value) {
		if (colorMapping != null)
			return colorMapping.apply(value);

		return Color.GRAY;
	}

	protected Color colorMapping2D(float x, float y) {
		if (colorMapping2D == null)
			return Color.DARK_GRAY;

		return colorMapping2D.apply(x, y);
	}

	public void resetViewTransformation() {
		dimensionalityReductionPipeline = null;
		colorLookup.clear();
	}

	public DimRed getDimRedMethod() {
		return this.dimRed;
	}

	public void setDimRedMethod(DimRed dimRed) {
		this.dimRed = dimRed;

		resetViewTransformation();

		for (Runnable listener : new ArrayList<Runnable>(dimRedChangeListeners))
			listener.run();
	}

	/**
	 * Registers a refresh action to be run whenever the dimensionality-reduction
	 * method changes (see {@link #setDimRedMethod(DimRed)}). Several views can share
	 * one transformation, so each registers its own refresh here and they all stay in
	 * sync regardless of which view triggered the switch.
	 *
	 * @param listener
	 *            the refresh action, ignored when null
	 */
	public void addDimRedChangeListener(Runnable listener) {
		if (listener != null)
			dimRedChangeListeners.add(listener);
	}

	/**
	 * Removes a previously registered refresh action.
	 *
	 * @param listener
	 *            the action to remove
	 */
	public void removeDimRedChangeListener(Runnable listener) {
		dimRedChangeListeners.remove(listener);
	}
}
