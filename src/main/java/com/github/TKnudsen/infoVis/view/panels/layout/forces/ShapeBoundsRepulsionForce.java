package com.github.TKnudsen.infoVis.view.panels.layout.forces;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import de.javagl.geom.Points;
import de.javagl.layoutanalyzer.AspectData;
import de.javagl.layoutanalyzer.aspects.AbstractAspect;
import de.javagl.layoutanalyzer.aspects.Aspect;
import de.javagl.layoutanalyzer.objects.LayoutObject;

/**
 * {@link Aspect} that pushes apart the bounds of {@link LayoutObject} shapes
 * that overlap. A revised reimplementation of javagl's own aspect of the same
 * purpose, using {@link Disjoins}.
 *
 * @version 1.0
 * @since 2026
 */
public class ShapeBoundsRepulsionForce extends AbstractAspect implements Aspect {

	private final Point2D minDisjoinMovement = new Point2D.Double();

	public ShapeBoundsRepulsionForce() {
		super("ShapeBoundsRepulsionForce");
	}

	@Override
	public AspectData computeLayoutData(List<? extends LayoutObject> layoutObjects) {
		Objects.requireNonNull(layoutObjects, "layoutObjects must not be null");

		AspectData layoutData = new AspectData(Collections.unmodifiableList(new ArrayList<>(layoutObjects)),
				getWeight());

		for (int i = 0; i < layoutObjects.size(); i++)
			for (int j = i + 1; j < layoutObjects.size(); j++)
				computeForce(layoutData, layoutObjects.get(i), layoutObjects.get(j));

		return layoutData;
	}

	private void computeForce(AspectData layoutData, LayoutObject layoutObject0, LayoutObject layoutObject1) {
		Point2D force0 = layoutData.getForce(layoutObject0);
		Point2D force1 = layoutData.getForce(layoutObject1);

		try {
			Rectangle2D bounds0 = layoutObject0.getShapeBounds();
			Rectangle2D bounds1 = layoutObject1.getShapeBounds();
			Disjoins.computeMinDisjoinMovement(bounds0, bounds1, minDisjoinMovement);

			Points.addScaled(force0, 0.5, minDisjoinMovement, force0);
			Points.addScaled(force1, -0.5, minDisjoinMovement, force1);
		} catch (NullPointerException e) {
			// a layout object without a shape yet (e.g. before first layout pass)
			// contributes no force rather than failing the whole layout step
		}

		layoutData.setForce(layoutObject0, force0);
		layoutData.setForce(layoutObject1, force1);
	}
}
