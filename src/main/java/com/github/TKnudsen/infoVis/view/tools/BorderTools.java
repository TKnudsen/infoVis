package com.github.TKnudsen.infoVis.view.tools;

import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * <p>
 * Helpers for applying titled borders directly or wrapping components when an
 * additional container is intentional. Prefer {@link #setTitle(JComponent, String)}
 * when the component owns its border.
 * </p>
 *
 * @version 1.1
 */
public class BorderTools {

	/**
	 * Applies a standard Swing titled border directly, without adding a container.
	 * Replaces the component's existing border; use {@link #wrapWithTitle} when the
	 * existing border must be preserved.
	 *
	 * @param component the component that owns the border
	 * @param title the border title
	 */
	public static void setTitle(JComponent component, String title) {
		component.setBorder(BorderFactory.createTitledBorder(title));
	}

	/**
	 * Wraps a component in a titled panel, preserving the component's own border.
	 * Use when the additional grouping container is intentional; otherwise prefer
	 * {@link #setTitle(JComponent, String)}.
	 *
	 * @param title the wrapper's border title
	 * @param component the component to wrap
	 * @return the enclosing titled panel
	 */
	public static JPanel wrapWithTitle(String title, JComponent component) {
		JPanel panel = new JPanel(new GridLayout(1, 1));
		panel.add(component);
		setTitle(panel, title);
		return panel;
	}
}
