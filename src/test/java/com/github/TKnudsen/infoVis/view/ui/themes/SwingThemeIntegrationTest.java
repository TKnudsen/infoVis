package com.github.TKnudsen.infoVis.view.ui.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import org.junit.Test;

import com.github.TKnudsen.infoVis.view.ui.NimbusUITools;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager.ThemePreset;

/**
 * <p>
 * Exercises installed Swing delegates and rendered controls across theme changes,
 * including numeric editors, selection state and preservation of data models.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
public class SwingThemeIntegrationTest {

	@Test
	public void startupOutsideEdtCompletesBeforeReturning() {
		NimbusUITools.switchToNimbus();
		assertEquals("Nimbus", UIManager.getLookAndFeel().getID());
		assertEquals(VisualizationThemeManager.getInstance().getTheme().getBackgroundColor(),
				UIManager.getColor("nimbusLightBackground"));
	}

	@Test
	public void existingControlsRepaintWithLightAndDarkPalettes() throws Exception {
		onEdt(() -> {
			var manager = VisualizationThemeManager.getInstance();
			manager.setThemePreset(ThemePreset.NIMBUS_UI_TOOLS, false);
			JSpinner spinner = new JSpinner(new SpinnerNumberModel(175, 0, 1000, 1));
			Object model = spinner.getModel();
			JTable table = new JTable(new DefaultTableModel(new Object[][] { { "warning", 175 } },
					new Object[] { "File", "Length" }));
			var sorter = new TableRowSorter<>(table.getModel());
			table.setRowSorter(sorter);
			table.setRowSelectionInterval(0, 0);
			JLabel severity = new JLabel("Critical");
			severity.setForeground(Color.RED);
			JPanel gallery = gallery(spinner, table, severity);
			refresh(gallery, manager.getTheme());
			int dark = editorBrightness(spinner);
			writeGallery(gallery, "nimbus-dark");
			manager.setThemePreset(ThemePreset.NIMBUS_LIGHT, true);
			refresh(gallery, manager.getTheme());
			int light = editorBrightness(spinner);
			assertTrue("Nimbus editor visibly brightens: " + dark + " -> " + light, light > dark + 100);
			assertEquals(Color.BLACK, ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().getForeground());
			assertEquals(Color.RED, severity.getForeground());
			assertSame(model, spinner.getModel());
			assertSame(sorter, table.getRowSorter());
			assertEquals(0, table.getSelectedRow());
			assertTrue("Nimbus menu background becomes light", brightness((JComponent) gallery.getComponent(11)) > 180);
            assertTrue("Nimbus table header becomes light", brightness(table.getTableHeader()) > 180);
            assertTrue("Nimbus button becomes light", brightness((JComponent) gallery.getComponent(2)) > 180);
            writeGallery(gallery, "nimbus-light");
			manager.setThemePreset(ThemePreset.CLASSIC, true);
			refresh(gallery, manager.getTheme());
			assertEquals(UIManager.getCrossPlatformLookAndFeelClassName(), UIManager.getLookAndFeel().getClass().getName());
			assertTrue(editorBrightness(spinner) > 180);
			assertTrue("Classic menu background stays light", brightness((JComponent) gallery.getComponent(11)) > 180);
            writeGallery(gallery, "classic");
			manager.setThemePreset(ThemePreset.NIMBUS_UI_TOOLS, true);
			refresh(gallery, manager.getTheme());
			assertTrue(editorBrightness(spinner) < 100);
			assertSame(model, spinner.getModel());
		});
	}

	@Test
	public void metricsRetainClassicAndNimbusStartupRetainsCurrentPalette() throws Exception {
		onEdt(() -> {
			var manager = VisualizationThemeManager.getInstance();
			manager.setThemePreset(ThemePreset.CLASSIC, false);
			Object classic = UIManager.getLookAndFeel();
			manager.setBaseFontSize(15);
			assertSame(classic, UIManager.getLookAndFeel());
			assertEquals(15, UIManager.getFont("Label.font").getSize());
			manager.setTheme(manager.getTheme().withGlobalOffset(5));
			assertSame(classic, UIManager.getLookAndFeel());
			manager.setThemePreset(ThemePreset.NIMBUS_LIGHT, true);
			NimbusUITools.switchToNimbus();
			assertEquals("Nimbus", UIManager.getLookAndFeel().getID());
			assertEquals(new Color(237, 237, 237), UIManager.getColor("nimbusLightBackground"));
			assertEquals(15, manager.getBaseFontSize());
			assertEquals(1.25, NimbusUITools.getScaleFactor(), 0.001);
			assertEquals(15, NimbusUITools.getStandardFont().getSize());
			manager.resetToDefault();
			assertEquals(NimbusUITools.textFieldColor, UIManager.getColor("nimbusLightBackground"));
		});
	}

	@Test
	public void frameCreationKeepsSelectedStyleAndExistingWindowsRefresh() throws Exception {
		onEdt(() -> {
			var manager = VisualizationThemeManager.getInstance();
			manager.setThemePreset(ThemePreset.CLASSIC, false);
			var frame = new com.github.TKnudsen.infoVis.view.frames.SVGFrame("Theme regression");
			try {
				assertEquals(UIManager.getCrossPlatformLookAndFeelClassName(), UIManager.getLookAndFeel().getClass().getName());
				assertEquals(Color.WHITE, manager.getTheme().getBackgroundColor());
				JSpinner spinner = new JSpinner();
				frame.add(spinner); frame.pack();
				manager.setThemePreset(ThemePreset.NIMBUS_UI_TOOLS, true);
				assertTrue(editorBrightness(spinner) < 100);
				manager.setThemePreset(ThemePreset.NIMBUS_LIGHT, true);
				assertTrue(editorBrightness(spinner) > 180);
				assertEquals(Color.BLACK, frame.getJMenuBar().getMenu(0).getForeground());
				assertEquals("Nimbus Dark", frame.getJMenuBar().getMenu(1).getItem(0).getText());
			} finally { frame.dispose(); }
		});
	}

	@Test
	public void existingMenuTreeAdoptsPaletteAndPreservesExplicitColors() throws Exception {
		onEdt(() -> {
			var manager = VisualizationThemeManager.getInstance();
			manager.setThemePreset(ThemePreset.CLASSIC, false);
			var frame = new com.github.TKnudsen.infoVis.view.frames.SVGFrame("Menu palette regression");
			try {
				JMenu root = frame.getJMenuBar().getMenu(0);
				JMenu nested = new JMenu("Nested");
				JMenuItem item = new JMenuItem("Action");
				JMenuItem custom = new JMenuItem("Explicit warning");
				custom.setForeground(Color.RED);
				nested.add(item);
				nested.add(custom);
				root.add(nested);
				JLabel severity = new JLabel("Warning");
				severity.setForeground(Color.ORANGE);
				frame.add(severity);
				frame.pack();
				for (ThemePreset preset : new ThemePreset[] { ThemePreset.NIMBUS_UI_TOOLS,
						ThemePreset.NIMBUS_LIGHT, ThemePreset.CLASSIC, ThemePreset.NIMBUS_LIGHT }) {
					manager.setThemePreset(preset, true);
					Color foreground = manager.getTheme().getFontColor();
					for (int i = 0; i < frame.getJMenuBar().getMenuCount(); i++) {
						assertEquals(foreground, frame.getJMenuBar().getMenu(i).getForeground());
					}
					assertEquals(foreground, nested.getForeground());
					assertEquals(foreground, item.getForeground());
					assertEquals(Color.RED, custom.getForeground());
					assertEquals(Color.ORANGE, severity.getForeground());
				}
			} finally {
				frame.dispose();
			}
		});
	}

	@Test
	public void listenersObserveUpdatedSwingDefaultsAndDisabledTextHasContrast() throws Exception {
		onEdt(() -> {
			var manager = VisualizationThemeManager.getInstance();
			try (var subscription = manager.addThemeChangeListener((oldTheme, newTheme) -> {
				assertEquals(newTheme.getFontColor(), UIManager.getColor("Label.foreground"));
				assertTrue(SwingUtilities.isEventDispatchThread());
			})) {
				manager.setThemePreset(ThemePreset.NIMBUS_LIGHT, false);
				JSpinner spinner = new JSpinner();
				spinner.setEnabled(false);
				refresh(spinner, manager.getTheme());
				assertTrue(editorBrightness(spinner) > 180);
				Color disabled = UIManager.getColor("textInactiveText");
				assertTrue(disabled.getRed() < 150);
				manager.setThemePreset(ThemePreset.NIMBUS_UI_TOOLS, false);
			}
		});
	}

	private static JPanel gallery(JSpinner spinner, JTable table, JLabel severity) {
		JPanel panel = new JPanel(new GridLayout(0, 2, 12, 12));
		panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		panel.add(new JLabel("Minimum / Warning")); panel.add(spinner);
		panel.add(new JButton("Select Folder")); panel.add(new JComboBox<>(new String[] { "Absolute Path Length" }));
		panel.add(table.getTableHeader()); panel.add(severity);
		panel.add(new JCheckBox("Quality assessment", true)); panel.add(new JProgressBar());
		JSpinner disabled = new JSpinner(new SpinnerNumberModel(225, 0, 1000, 1)); disabled.setEnabled(false);
		panel.add(new JLabel("Disabled threshold")); panel.add(disabled);
		panel.add(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JLabel("Folders"), new JLabel("Files")));
		JMenuBar bar = new JMenuBar(); bar.add(new JMenu("Theme")); panel.add(bar);
		panel.setSize(600, 330);
		return panel;
	}

	private static void refresh(JComponent component, VisualizationTheme theme) {
		SwingUtilities.updateComponentTreeUI(component);
		// Conservative application must retain explicitly assigned severity colors.
		VisualizationThemeUtils.applyThemeRecursively(component, theme);
		layout(component);
	}

	private static void layout(java.awt.Container container) {
		container.doLayout();
		for (var child : container.getComponents())
			if (child instanceof java.awt.Container nested) layout(nested);
	}

	private static int editorBrightness(JSpinner spinner) {
		spinner.setSize(240, 32); layout(spinner);
		var editor = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
		BufferedImage image = render(editor);
		Color color = new Color(image.getRGB(image.getWidth() / 3, image.getHeight() / 2));
		return (color.getRed() + color.getGreen() + color.getBlue()) / 3;
	}

    private static int brightness(JComponent component) {
        var image = render(component);
        Color color = new Color(image.getRGB(image.getWidth() - 10, image.getHeight() / 2));
        return (color.getRed() + color.getGreen() + color.getBlue()) / 3;
    }

	private static BufferedImage render(JComponent component) {
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try { component.printAll(graphics); } finally { graphics.dispose(); }
		return image;
	}

	private static void writeGallery(JPanel panel, String name) {
		try {
			layout(panel);
			File directory = new File("target/theme-gallery");
			directory.mkdirs();
			ImageIO.write(render(panel), "png", new File(directory, name + ".png"));
		} catch (java.io.IOException exception) { throw new RuntimeException(exception); }
	}

	private static void onEdt(Runnable action) throws Exception {
		SwingUtilities.invokeAndWait(action);
	}
}
