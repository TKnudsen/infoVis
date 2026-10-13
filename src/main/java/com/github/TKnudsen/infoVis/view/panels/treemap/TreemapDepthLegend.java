package com.github.TKnudsen.infoVis.view.panels.treemap;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.util.Objects;

import javax.swing.JComponent;

import com.github.TKnudsen.infoVis.view.painters.treemap.TreemapDepthColors;

/**
 * Compact numbered legend using the same depth palette as the treemap. Labels
 * are omitted when a swatch is too narrow; its tooltip still identifies depth.
 * Semantic colors such as warnings or selection are independent of this ramp.
 *
 * @version 1.02
 * @since 2026
 */
public class TreemapDepthLegend extends JComponent implements com.github.TKnudsen.infoVis.view.interaction.IClickSelection<Integer> {

	private static final long serialVersionUID = 1L;
	private TreemapDepthColors palette;
	private Integer hoveredDepth;

	public TreemapDepthLegend(TreemapDepthColors palette) {
		setPalette(palette);
		setToolTipText("");
		setPreferredSize(new Dimension(320, 22));
		addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
			@Override public void mouseMoved(MouseEvent event) {
				var hits = getElementsAtPoint(event.getPoint());
				hoveredDepth = hits.isEmpty() ? null : hits.get(0);
				repaint();
			}
		});
		addMouseListener(new java.awt.event.MouseAdapter() {
			@Override public void mouseExited(MouseEvent event) { hoveredDepth = null; repaint(); }
		});
	}

	public void setPalette(TreemapDepthColors palette) {
		this.palette = Objects.requireNonNull(palette);
		hoveredDepth = null;
		repaint();
	}

	public TreemapDepthColors getPalette() { return palette; }

	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);
		Graphics2D g2 = (Graphics2D) graphics.create();
		try {
			int levels = palette.getMaximumDepth() + 1;
			for (int depth = 0; depth < levels; depth++) {
				int left = (int) ((long) depth * getWidth() / levels);
				int right = (int) ((long) (depth + 1) * getWidth() / levels);
				Color gray = palette.getColor(depth);
				g2.setColor(gray);
				g2.fillRect(left, 2, Math.max(0, right - left - 1), Math.max(0, getHeight() - 4));
				if (Integer.valueOf(depth).equals(hoveredDepth)) {
					g2.setColor(gray.getRed() < 128 ? Color.WHITE : Color.BLACK);
					g2.setStroke(new java.awt.BasicStroke(2));
					g2.drawRect(left + 1, 2, Math.max(0, right - left - 3), Math.max(0, getHeight() - 5));
				}
				String label = palette.getDepthLabel(depth);
				int textWidth = g2.getFontMetrics().stringWidth(label);
				if (right - left >= textWidth + 6 && getHeight() >= g2.getFontMetrics().getHeight() + 4) {
					g2.setColor(gray.getRed() < 128 ? Color.WHITE : Color.BLACK);
					g2.drawString(label, left + (right - left - textWidth) / 2,
							(getHeight() - g2.getFontMetrics().getHeight()) / 2 + g2.getFontMetrics().getAscent());
				}
			}
		} finally { g2.dispose(); }
	}

	@Override public java.util.List<Integer> getElementsAtPoint(java.awt.Point point) {
		if (point == null || getWidth() <= 0 || point.x < 0 || point.x >= getWidth()
				|| point.y < 2 || point.y >= getHeight() - 2) return java.util.List.of();
		return java.util.List.of((int) ((long) point.x * (palette.getMaximumDepth() + 1) / getWidth()));
	}

	@Override public String getToolTipText(MouseEvent event) {
		if (getWidth() <= 0 || event.getX() < 0 || event.getX() >= getWidth()) return null;
		int depth = (int) ((long) event.getX() * (palette.getMaximumDepth() + 1) / getWidth());
		return "Hierarchy depth " + palette.getDepthLabel(depth) + " (root = 0); + includes all deeper folders";
	}
}
