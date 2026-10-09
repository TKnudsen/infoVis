package com.github.TKnudsen.infoVis.view.painters;

/**
 * Painter whose drawn size is scaled relative to the largest painted element,
 * for example the largest cluster in a view.
 *
 * @version 1.0
 * @since 2026
 */
public interface RelativeSizePainter {

	/**
	 * @return the size as a fraction of the largest element, typically in (0, 1]
	 */
	double getRelativeSize();

	/**
	 * @param relativeSize the size as a fraction of the largest element, typically
	 *                     in (0, 1]
	 */
	void setRelativeSize(double relativeSize);
}
