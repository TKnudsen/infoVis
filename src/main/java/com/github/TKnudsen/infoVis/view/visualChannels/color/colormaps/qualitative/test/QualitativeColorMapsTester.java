package com.github.TKnudsen.infoVis.view.visualChannels.color.colormaps.qualitative.test;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.visualChannels.color.colormaps.qualitative.AbstractQualitativeColorMap;

/**
 * Manual demo showing every qualitative color map in the
 * {@code ...color.colormaps.qualitative} package side by side. The maps are
 * discovered by reflection over the package's code source (classes directory in
 * the IDE, jar when packaged), so a newly added implementation shows up without
 * touching this tester. Each map is rendered as a labelled row of swatches
 * produced by {@link AbstractQualitativeColorMap#getColors(int)}; a spinner at
 * the top changes how many colors are requested from every map at once, which
 * makes the cycling / interpolation behaviour of the different maps easy to
 * compare.
 *
 * @since 2026
 */
public class QualitativeColorMapsTester {

	public static void main(String[] args) {
		List<AbstractQualitativeColorMap> maps = discover();

		JSpinner countSpinner = new JSpinner(new SpinnerNumberModel(12, 1, 64, 1));
		JPanel header = new JPanel(new BorderLayout(8, 0));
		header.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
		header.add(new JLabel("Qualitative color maps (" + maps.size() + ")  -  colors requested per map:"),
				BorderLayout.WEST);
		header.add(countSpinner, BorderLayout.CENTER);

		ColorMapRows rows = new ColorMapRows(maps, 12);
		countSpinner.addChangeListener(e -> rows.setColorCount((Integer) countSpinner.getValue()));

		JScrollPane scroll = new JScrollPane(rows);
		scroll.getVerticalScrollBar().setUnitIncrement(16);

		JPanel content = new JPanel(new BorderLayout());
		content.add(header, BorderLayout.NORTH);
		content.add(scroll, BorderLayout.CENTER);

		SVGFrameTools.dropSVGFrame(content, "Qualitative Color Maps Tester", 980, 640);
	}

	/** All instantiable qualitative color maps in the package, sorted by class name. */
	private static List<AbstractQualitativeColorMap> discover() {
		List<AbstractQualitativeColorMap> maps = new ArrayList<>();
		for (String className : classNames(AbstractQualitativeColorMap.class.getPackageName())) {
			try {
				Class<?> c = Class.forName(className, false, AbstractQualitativeColorMap.class.getClassLoader());
				if (!AbstractQualitativeColorMap.class.isAssignableFrom(c) || c.isInterface()
						|| Modifier.isAbstract(c.getModifiers()))
					continue;
				maps.add(instantiate(c));
			} catch (Throwable ignored) {
				// not loadable, no accessible constructor / singleton -> skip
			}
		}
		maps.sort(Comparator.comparing(m -> m.getClass().getSimpleName()));
		return maps;
	}

	/** Prefers a public static no-arg getInstance(), falling back to the no-arg constructor. */
	private static AbstractQualitativeColorMap instantiate(Class<?> c) throws Exception {
		try {
			Method getInstance = c.getMethod("getInstance");
			if (Modifier.isStatic(getInstance.getModifiers())
					&& AbstractQualitativeColorMap.class.isAssignableFrom(getInstance.getReturnType()))
				return (AbstractQualitativeColorMap) getInstance.invoke(null);
		} catch (NoSuchMethodException noSingleton) {
			// fall through to the constructor
		}
		return (AbstractQualitativeColorMap) c.getDeclaredConstructor().newInstance();
	}

	/** Fully-qualified names of the .class files directly in the given package. */
	private static List<String> classNames(String pkg) {
		List<String> names = new ArrayList<>();
		CodeSource source = AbstractQualitativeColorMap.class.getProtectionDomain().getCodeSource();
		if (source == null || source.getLocation() == null)
			return names;
		String pkgPath = pkg.replace('.', '/');
		try {
			Path location = Paths.get(source.getLocation().toURI());
			if (Files.isDirectory(location)) {
				Path dir = location.resolve(pkgPath);
				if (Files.isDirectory(dir))
					try (Stream<Path> files = Files.list(dir)) {
						files.map(p -> p.getFileName().toString())
								.filter(f -> f.endsWith(".class") && !f.contains("$"))
								.forEach(f -> names.add(pkg + '.' + f.substring(0, f.length() - ".class".length())));
					}
			} else {
				try (JarFile jar = new JarFile(location.toFile())) {
					String prefix = pkgPath + '/';
					Enumeration<JarEntry> entries = jar.entries();
					while (entries.hasMoreElements()) {
						String name = entries.nextElement().getName();
						if (name.startsWith(prefix) && name.endsWith(".class") && !name.contains("$")
								&& name.indexOf('/', prefix.length()) < 0)
							names.add(name.substring(0, name.length() - ".class".length()).replace('/', '.'));
					}
				}
			}
		} catch (URISyntaxException | IOException ignored) {
			// unresolvable code source -> empty list
		}
		return names;
	}

	/** Vertical stack of one labelled swatch row per color map. */
	private static final class ColorMapRows extends JPanel {

		private static final long serialVersionUID = 1L;

		private final List<AbstractQualitativeColorMap> maps;
		private int colorCount;

		ColorMapRows(List<AbstractQualitativeColorMap> maps, int colorCount) {
			this.maps = maps;
			this.colorCount = colorCount;
			setBackground(Color.WHITE);
		}

		void setColorCount(int colorCount) {
			this.colorCount = Math.max(1, colorCount);
			revalidate();
			repaint();
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(940, Math.max(1, maps.size()) * ROW_HEIGHT + 10);
		}

		private static final int ROW_HEIGHT = 56;
		private static final int LABEL_WIDTH = 320;
		private static final int MARGIN = 10;

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g;
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

			int swatchX = MARGIN + LABEL_WIDTH + MARGIN;
			int swatchWidth = getWidth() - swatchX - MARGIN;
			if (swatchWidth < 10)
				swatchWidth = 10;

			Font labelFont = getFont().deriveFont(Font.PLAIN, 12f);
			g2.setFont(labelFont);

			for (int row = 0; row < maps.size(); row++) {
				AbstractQualitativeColorMap map = maps.get(row);
				int y = row * ROW_HEIGHT + MARGIN;
				int h = ROW_HEIGHT - 2 * 8;

				g2.setColor(Color.DARK_GRAY);
				g2.drawString(map.getClass().getSimpleName(), MARGIN, y + h / 2 + 4);

				Color[] colors;
				try {
					colors = map.getColors(colorCount);
				} catch (RuntimeException ex) {
					g2.setColor(Color.RED);
					g2.drawString("getColors(" + colorCount + ") failed: " + ex.getClass().getSimpleName(), swatchX,
							y + h / 2 + 4);
					continue;
				}
				if (colors == null || colors.length == 0) {
					g2.setColor(Color.GRAY);
					g2.drawString("(no colors)", swatchX, y + h / 2 + 4);
					continue;
				}

				double cellWidth = (double) swatchWidth / colors.length;
				for (int i = 0; i < colors.length; i++) {
					int x = swatchX + (int) Math.round(i * cellWidth);
					int w = (int) Math.round((i + 1) * cellWidth) - (int) Math.round(i * cellWidth);
					g2.setColor(colors[i] == null ? Color.LIGHT_GRAY : colors[i]);
					g2.fillRect(x, y, w, h);
					g2.setColor(Color.WHITE);
					g2.drawRect(x, y, w, h);
				}
			}
		}
	}
}
