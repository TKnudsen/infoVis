package com.github.TKnudsen.infoVis.va.events;

import java.beans.PropertyChangeEvent;

/**
 * Fired by a backend aggregation-orchestrating competence whenever the
 * active aggregation level (how many/which {@link
 * com.github.TKnudsen.infoVis.va.aggregates.VisualAggregate}s are currently
 * visible) changes -- the domain-agnostic counterpart to project-specific
 * events such as relation-discovery's own {@code AggregationChangeEvent}
 * family. Carries only the old/new level, not a new tree: the underlying
 * hierarchy structure does not change when the level changes, so a listener
 * already holding a reference to it (e.g. a dendrogram view) only needs to
 * re-apply the new level to what it already has.
 *
 * <p>
 * See {@link com.github.TKnudsen.infoVis.va.aggregates.VisualAggregate}'s
 * Javadoc for this event's place in the planned {@code visual-analytics}
 * extraction.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class AggregationLevelChangedEvent extends PropertyChangeEvent {

	private static final long serialVersionUID = 1L;

	public static final String PROPERTY_AGGREGATION_LEVEL = "aggregationLevel";

	public AggregationLevelChangedEvent(Object source, int oldLevel, int newLevel) {
		super(source, PROPERTY_AGGREGATION_LEVEL, oldLevel, newLevel);
	}

	public int getOldLevel() {
		return (Integer) getOldValue();
	}

	public int getNewLevel() {
		return (Integer) getNewValue();
	}
}
