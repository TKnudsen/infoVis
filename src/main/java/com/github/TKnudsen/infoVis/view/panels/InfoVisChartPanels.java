package com.github.TKnudsen.infoVis.view.panels;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Objects;

import com.github.TKnudsen.infoVis.view.painters.buttons.ButtonPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.CloseButtonPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.FilterPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.IconBasedButtonPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.MinusPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.PlusPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.TriangleArrowButtonPainter;
import com.github.TKnudsen.infoVis.view.painters.buttons.TriangleArrowButtonPainter.Direction;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter.HorizontalStringAlignment;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter.VerticalStringAlignment;
import com.github.TKnudsen.infoVis.view.painters.string.TitlePainter;
import com.github.TKnudsen.infoVis.view.panels.buttons.ChartButton;

/**
 * <p>
 * Static helper methods for {@link InfoVisChartPanel}, e.g. adding a
 * {@link TitlePainter} with a given alignment.
 * </p>
 *
 * @version 1.0
 */
public class InfoVisChartPanels {

	public static final int DEFAULT_BUTTON_SIZE = 18;

	/**
	 * Adds a close button in the upper right corner. The button is drawn last, so it lies on top of the other painters.
	 */
	public static ChartButton addCloseButton(InfoVisChartPanel panel, Runnable onClose) {
		return addCloseButton(panel, DEFAULT_BUTTON_SIZE, onClose);
	}

	public static ChartButton addCloseButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new CloseButtonPainter(Color.BLACK, Color.GRAY), size, onClick);
	}

	public static ChartButton addPlusButton(InfoVisChartPanel panel, Runnable onClick) {
		return addPlusButton(panel, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addPlusButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new PlusPainter(Color.BLACK, Color.GRAY, Color.WHITE), size, onClick);
	}

	public static ChartButton addMinusButton(InfoVisChartPanel panel, Runnable onClick) {
		return addMinusButton(panel, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addMinusButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new MinusPainter(Color.BLACK, Color.GRAY, Color.WHITE), size, onClick);
	}

	public static ChartButton addFilterButton(InfoVisChartPanel panel, Runnable onClick) {
		return addFilterButton(panel, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addFilterButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new FilterPainter(Color.BLACK, Color.GRAY, Color.WHITE), size, onClick);
	}

	public static ChartButton addIconButton(InfoVisChartPanel panel, BufferedImage icon, Runnable onClick) {
		return addIconButton(panel, icon, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addIconButton(InfoVisChartPanel panel, BufferedImage icon, int size, Runnable onClick) {
		return addButton(panel, new IconBasedButtonPainter(Color.BLACK, Color.GRAY, icon), size, onClick);
	}

	public static ChartButton addLeftArrowButton(InfoVisChartPanel panel, Runnable onClick) {
		return addLeftArrowButton(panel, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addLeftArrowButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new TriangleArrowButtonPainter(Color.BLACK, Color.GRAY, Color.WHITE, Direction.LEFT),
				size, onClick);
	}

	public static ChartButton addRightArrowButton(InfoVisChartPanel panel, Runnable onClick) {
		return addRightArrowButton(panel, DEFAULT_BUTTON_SIZE, onClick);
	}

	public static ChartButton addRightArrowButton(InfoVisChartPanel panel, int size, Runnable onClick) {
		return addButton(panel, new TriangleArrowButtonPainter(Color.BLACK, Color.GRAY, Color.WHITE, Direction.RIGHT),
				size, onClick);
	}

	private static ChartButton addButton(InfoVisChartPanel panel, ButtonPainter painter, int size, Runnable onClick) {
		Objects.requireNonNull(panel);

		ChartButton button = new ChartButton(panel, painter, size, false, onClick);
		panel.addChartPainter(button);
		return button;
	}


	public static TitlePainter addTitle(InfoVisChartPanel panel, String title) {
		return addTitle(panel, title, HorizontalStringAlignment.CENTER, VerticalStringAlignment.UP);
	}

	public static TitlePainter addTitle(InfoVisChartPanel panel, String title,
			HorizontalStringAlignment horizontalStringAlignment, VerticalStringAlignment verticalStringAlignment) {
		Objects.requireNonNull(panel);

		TitlePainter titlePainter = new TitlePainter(title);
		titlePainter.setBackgroundPaint(null);
		titlePainter.setHorizontalStringAlignment(horizontalStringAlignment);
		titlePainter.setVerticalStringAlignment(verticalStringAlignment);
		panel.addChartPainter(titlePainter);

		return titlePainter;
	}

}
