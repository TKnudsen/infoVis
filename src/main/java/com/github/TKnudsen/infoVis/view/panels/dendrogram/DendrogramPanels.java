package com.github.TKnudsen.infoVis.view.panels.dendrogram;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.infoVis.view.painters.dendrogram.DendrogramMetric;

import de.javagl.selection.SelectionModel;
import de.javagl.selection.SelectionModels;

/**
 * Static factory for {@link DendrogramPanel}, mirroring the shape of
 * {@code ScatterPlots} in the scatterplot package: a plain
 * {@link #create(Object, Function, DendrogramMetric)} for the common single
 * -panel case, plus {@link #createLinked(Object, Function, DendrogramMetric, int)}
 * for the multi-panel, shared-model case that would otherwise require a
 * caller to construct three {@link SelectionModel}s by hand and pass the same
 * triple into every panel (see {@code DendrogramPanelTester} for that pattern
 * written out manually).
 *
 * @version 1.0
 * @since 2026
 */
public class DendrogramPanels {

	private DendrogramPanels() {
	}

	/** A single panel with its own private selection/highlight/filter models. */
	public static <T> DendrogramPanel<T> create(T root, Function<T, List<T>> childrenFunction,
			DendrogramMetric<T> metric) {
		return new DendrogramPanel<>(root, childrenFunction, metric);
	}

	/** A single panel sharing the given selection/highlight/filter models with whatever else already holds them. */
	public static <T> DendrogramPanel<T> create(T root, Function<T, List<T>> childrenFunction,
			DendrogramMetric<T> metric, SelectionModel<T> selectionModel, SelectionModel<T> highlightModel,
			SelectionModel<T> filterModel) {
		return new DendrogramPanel<>(root, childrenFunction, metric, selectionModel, highlightModel, filterModel);
	}

	/**
	 * {@code panelCount} panels over the same tree, all sharing one freshly
	 * created selection/highlight/filter model triple -- selecting, hovering or
	 * right-click-filtering a node in any one of them is reflected in all the
	 * others. Each panel starts at {@code root}'s own aggregation level (1); call
	 * {@link DendrogramPanel#setAggregationLevel(int)} on the panels individually
	 * to show different cuts of the tree, as {@code DendrogramPanelTester} does.
	 *
	 * @param panelCount how many linked panels to create, at least 1
	 */
	public static <T> List<DendrogramPanel<T>> createLinked(T root, Function<T, List<T>> childrenFunction,
			DendrogramMetric<T> metric, int panelCount) {
		if (panelCount < 1)
			throw new IllegalArgumentException("panelCount must be at least 1, given " + panelCount);

		SelectionModel<T> selectionModel = SelectionModels.create();
		SelectionModel<T> highlightModel = SelectionModels.create();
		SelectionModel<T> filterModel = SelectionModels.create();

		List<DendrogramPanel<T>> panels = new ArrayList<>(panelCount);
		for (int i = 0; i < panelCount; i++)
			panels.add(new DendrogramPanel<>(root, childrenFunction, metric, selectionModel, highlightModel,
					filterModel));
		return panels;
	}
}
