package com.github.TKnudsen.infoVis.view.ui.themes;

import java.awt.Color;
import java.awt.Window;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

/**
 * <p>
 * Applies the application-wide Swing palette before visualization listeners
 * update their custom painters. Nimbus painters are recreated on palette changes
 * because they cache derived colors. Metric changes retain the installed look
 * and feel. Only defaults owned by this bridge are restored when switching.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
final class SwingThemeSupport {

	private static final Map<String, Object> previousDefaults = new LinkedHashMap<>();
	private static VisualizationTheme lastTheme;
	private static String lastLookAndFeel;
	private static boolean lastFontSynchronization;

	private SwingThemeSupport() {
	}

	static void apply(VisualizationTheme theme, String lookAndFeelClass, boolean synchronizeFonts) {
		if (!SwingUtilities.isEventDispatchThread())
			throw new IllegalStateException("Swing themes must be applied on the EDT");
		boolean paletteChanged = lastTheme == null || !lastTheme.tokens().equals(theme.tokens());
		boolean lookChanged = !lookAndFeelClass.equals(UIManager.getLookAndFeel().getClass().getName())
				|| !lookAndFeelClass.equals(lastLookAndFeel);
		boolean metricsChanged = lastTheme == null || !lastTheme.getBaseFont().equals(theme.getBaseFont());
		boolean fontsChanged = synchronizeFonts && (!lastFontSynchronization || metricsChanged);
		if (paletteChanged || lookChanged) {
			restoreDefaults();
			boolean nimbus = lookAndFeelClass.equals(javax.swing.plaf.nimbus.NimbusLookAndFeel.class.getName());
			if (nimbus)
				applyNimbusPalette(theme);
			try {
				// Fresh Nimbus delegates also discard state-painter image caches.
				UIManager.setLookAndFeel(lookAndFeelClass);
			} catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException exception) {
				throw new IllegalStateException("Could not activate " + lookAndFeelClass, exception);
			}
			applyComponentDefaults(theme);
		}
		if (synchronizeFonts && (fontsChanged || paletteChanged || lookChanged)) {
			FontUIResource font = new FontUIResource(theme.getBaseFont());
			for (Object key : UIManager.getLookAndFeelDefaults().keySet().toArray()) {
				if (key instanceof String name && (name.endsWith(".font") || name.equals("defaultFont")))
					put(name, font);
			}
			put("defaultFont", font);
		}
		if (paletteChanged || lookChanged || fontsChanged) {
			for (Window window : Window.getWindows()) {
				if (!window.isDisplayable()) continue;
				SwingUtilities.updateComponentTreeUI(window);
				// Nimbus delegates can retain derived colors despite updated defaults.
				// Adopt the palette for UI-owned properties, preserving explicit styling.
				VisualizationThemeUtils.applyThemeRecursively(window, theme, false);
				window.invalidate();
				window.validate();
				window.repaint();
			}
		}
		lastTheme = theme;
		lastLookAndFeel = lookAndFeelClass;
		lastFontSynchronization = synchronizeFonts;
	}

	private static void applyNimbusPalette(VisualizationTheme theme) {
		Color background = theme.getBackgroundColor();
		put("control", resource(background));
		put("nimbusBase", resource(theme.getBorderColor()));
		put("nimbusBlueGrey", resource(background));
		put("nimbusLightBackground", resource(background));
		put("nimbusBorder", resource(theme.getBorderColor()));
		put("nimbusFocus", resource(theme.getSecondaryFontColor()));
		put("nimbusSelectionBackground", resource(theme.getHighlightColor()));
		put("text", resource(theme.getFontColor()));
		put("textForeground", resource(theme.getFontColor()));
		put("menuText", resource(theme.getFontColor()));
		put("info", resource(background));
		put("textInactiveText", resource(theme.getSecondaryFontColor()));
	}

	private static void applyComponentDefaults(VisualizationTheme theme) {
		ColorUIResource background = resource(theme.getBackgroundColor());
		ColorUIResource foreground = resource(theme.getFontColor());
		ColorUIResource disabled = resource(theme.getSecondaryFontColor());
		ColorUIResource selection = resource(theme.getHighlightColor());
		Color selectedText = (selection.getRed() * 299 + selection.getGreen() * 587
				+ selection.getBlue() * 114) / 1000 >= 128 ? Color.BLACK : Color.WHITE;
		String[] prefixes = { "Panel", "Viewport", "Label", "Button", "ToggleButton", "CheckBox",
				"RadioButton", "ComboBox", "Spinner", "TextField", "FormattedTextField", "PasswordField",
				"TextArea", "TextPane", "EditorPane", "List", "Tree", "Table", "TableHeader", "MenuBar",
				"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem", "PopupMenu", "ToolBar",
				"ToolTip", "ProgressBar", "SplitPane", "ScrollPane", "ScrollBar", "TabbedPane" };
		for (String prefix : prefixes) {
			put(prefix + ".background", background);
			put(prefix + ".foreground", foreground);
			put(prefix + ".disabledText", disabled);
			put(prefix + ".selectionBackground", selection);
			put(prefix + ".selectionForeground", resource(selectedText));
		}
		// Nimbus uses state-specific text colors, including the named spinner editor.
		for (Object key : UIManager.getLookAndFeelDefaults().keySet().toArray()) {
			if (!(key instanceof String name)) continue;
			if (name.endsWith(".textForeground"))
				put(name, name.contains("Disabled") ? disabled
						: name.contains("Selected") ? resource(selectedText) : foreground);
			else if (name.endsWith(".textBackground"))
				put(name, background);
		}
		put("TitledBorder.titleColor", foreground);
		put("Table.gridColor", resource(theme.getBorderColor()));
		put("Tree.textBackground", background);
		put("Tree.textForeground", foreground);
	}

	private static ColorUIResource resource(Color color) {
		return new ColorUIResource(color);
	}

	private static void put(String key, Object value) {
		if (!previousDefaults.containsKey(key)) {
			// Developer overrides survive setLookAndFeel; capture only those overrides.
			Object inherited = UIManager.getLookAndFeelDefaults().get(key);
			Object current = UIManager.get(key);
			previousDefaults.put(key, current == inherited ? null : current);
		}
		UIManager.put(key, value);
	}

	private static void restoreDefaults() {
		previousDefaults.forEach(UIManager::put);
		previousDefaults.clear();
	}
}
