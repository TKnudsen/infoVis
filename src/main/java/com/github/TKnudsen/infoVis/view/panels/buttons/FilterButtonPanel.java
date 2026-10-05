package com.github.TKnudsen.infoVis.view.panels.buttons;

import java.awt.Color;

import com.github.TKnudsen.infoVis.view.painters.buttons.FilterPainter;

/**
 * Swing button with a drawn filter symbol (triangle on a vertical bar).
 *
 * @version 1.1
 * @since 2018
 */
public class FilterButtonPanel extends InteractiveButtonPanel<FilterPainter> {

	private static final long serialVersionUID = 1L;

	public FilterButtonPanel(Color focusedColor, Color notFocusedColor) {
		super(new FilterPainter(focusedColor, notFocusedColor, Color.WHITE), "filter");
	}
}
