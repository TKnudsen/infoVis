package com.github.TKnudsen.infoVis.view.panels;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationTheme;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeHandler;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager.Subscription;

/**
 * Hosts {@code content} as a floating drawer that slides in/out from one edge
 * of {@code underneath}, animated, with a persistent handle tab docked at that
 * edge so the drawer's existence is discoverable even while collapsed.
 *
 * <p>
 * Two strategies for how {@code underneath} responds while the drawer is open,
 * chosen per instance via {@link Strategy}:
 * </p>
 * <ul>
 * <li>{@link Strategy#REFLOW} (the default) shrinks {@code underneath}'s own
 * bounds by however much of the drawer is currently showing, so nothing is ever
 * actually covered -- {@code underneath}'s own layout manager decides which of
 * ITS children give up the reclaimed space (e.g. a {@code
 * BorderLayout.CENTER} region absorbing it, while a sibling with its own
 * fixed/self-reported preferred size stays untouched).</li>
 * <li>{@link Strategy#OVERLAY} leaves {@code underneath} at its full size
 * always; the drawer simply draws on top of whatever is at that edge,
 * temporarily covering it. Cheaper (no relayout of {@code underneath} on every
 * animation tick) and appropriate when {@code underneath} has nothing valuable
 * sitting exactly at the edge the drawer slides in from.</li>
 * </ul>
 *
 * <p>
 * Reacts to {@link VisualizationTheme} changes like any other themed infoVis
 * widget: the handle's own colors (it is the only chrome this class actually
 * owns -- {@code underneath}/{@code content} keep whatever styling their caller
 * already gave them) are read from the current theme's tokens, not hardcoded.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class SlideOutPanel extends JLayeredPane implements VisualizationThemeHandler {

	private static final long serialVersionUID = 1L;

	/** Which edge of {@code underneath} the drawer slides in/out from. */
	public enum Edge {
		NORTH, SOUTH, EAST, WEST
	}

	/** @see SlideOutPanel's own class Javadoc */
	public enum Strategy {
		REFLOW, OVERLAY
	}

	private static final int HANDLE_THICKNESS = 18;
	private static final int ANIMATION_STEP_MS = 15;
	private static final int ANIMATION_TOTAL_MS = 200;

	private final JComponent underneath;
	private final JComponent content;
	private final JComponent handle;
	private final Edge edge;
	private final Strategy strategy;

	private boolean expanded = false;
	/**
	 * 0.0 = fully collapsed (content entirely off-screen past the edge), 1.0 =
	 * fully expanded.
	 */
	private double progress = 0.0;
	private Timer animationTimer;
	private final List<Consumer<Boolean>> expansionListeners = new ArrayList<>();

	private final VisualizationThemeManager themeManager;
	private VisualizationTheme currentTheme;
	private final Subscription themeSubscription;

	public SlideOutPanel(JComponent underneath, JComponent content, Edge edge) {
		this(underneath, content, edge, Strategy.REFLOW);
	}

	public SlideOutPanel(JComponent underneath, JComponent content, Edge edge, Strategy strategy) {
		this.underneath = underneath;
		this.content = content;
		this.edge = edge;
		this.strategy = strategy;
		this.handle = buildHandle();

		add(underneath, JLayeredPane.DEFAULT_LAYER);
		add(content, JLayeredPane.PALETTE_LAYER);
		add(handle, JLayeredPane.PALETTE_LAYER);

		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				layoutChildren();
			}
		});

		this.themeManager = VisualizationThemeManager.getInstance();
		this.currentTheme = themeManager.getTheme();
		this.themeSubscription = themeManager.addThemeChangeListener(this::handleThemeChange);
		applyTheme(currentTheme);
	}

	public boolean isExpanded() {
		return expanded;
	}

	public void setExpanded(boolean expanded) {
		if (this.expanded == expanded)
			return;
		this.expanded = expanded;
		animateTo(expanded ? 1.0 : 0.0);
		handle.repaint();
		for (Consumer<Boolean> listener : new ArrayList<>(expansionListeners))
			listener.accept(expanded);
	}

	public void toggle() {
		setExpanded(!expanded);
	}

	/**
	 * Notified whenever {@link #setExpanded(boolean)} actually changes state,
	 * regardless of whether it was this drawer's own handle or an external caller
	 * (e.g. a menu item) that triggered it.
	 */
	public void addExpansionListener(Consumer<Boolean> listener) {
		expansionListeners.add(listener);
	}

	/**
	 * Releases this panel's {@link VisualizationThemeManager} subscription. Call
	 * once this panel is permanently discarded.
	 */
	public void dispose() {
		if (themeSubscription != null)
			themeSubscription.close();
	}

	private boolean horizontal() {
		return edge == Edge.EAST || edge == Edge.WEST;
	}

	private JComponent buildHandle() {
		JPanel panel = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				Graphics2D g2 = (Graphics2D) g;
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				paintArrow(g2);
			}
		};
		panel.setOpaque(true);
		panel.setCursor(Cursor.getPredefinedCursor(horizontal() ? Cursor.HAND_CURSOR : Cursor.HAND_CURSOR));
		panel.setToolTipText("Show/hide");
		panel.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				toggle();
			}
		});
		return panel;
	}

	/**
	 * Points "into" {@code underneath} (the direction revealing the drawer pushes)
	 * while collapsed, and back out towards the edge while expanded -- same
	 * convention regardless of which edge this drawer is docked to.
	 */
	private void paintArrow(Graphics2D g2) {
		int cx = handle.getWidth() / 2;
		int cy = handle.getHeight() / 2;
		int size = 5;
		g2.setColor(currentTheme.getFontColor());

		int[] xs;
		int[] ys;
		boolean pointingTowardEdge = expanded;
		switch (edge) {
		case EAST -> {
			boolean right = pointingTowardEdge;
			xs = right ? new int[] { cx - size, cx - size, cx + size } : new int[] { cx + size, cx + size, cx - size };
			ys = new int[] { cy - size, cy + size, cy };
		}
		case WEST -> {
			boolean left = pointingTowardEdge;
			xs = left ? new int[] { cx + size, cx + size, cx - size } : new int[] { cx - size, cx - size, cx + size };
			ys = new int[] { cy - size, cy + size, cy };
		}
		case SOUTH -> {
			boolean down = pointingTowardEdge;
			ys = down ? new int[] { cy - size, cy - size, cy + size } : new int[] { cy + size, cy + size, cy - size };
			xs = new int[] { cx - size, cx + size, cx };
		}
		default -> { // NORTH
			boolean up = pointingTowardEdge;
			ys = up ? new int[] { cy + size, cy + size, cy - size } : new int[] { cy - size, cy - size, cy + size };
			xs = new int[] { cx - size, cx + size, cx };
		}
		}
		g2.fillPolygon(xs, ys, 3);
	}

	private int contentExtent() {
		Dimension preferred = content.getPreferredSize();
		return Math.max(1, horizontal() ? preferred.width : preferred.height);
	}

	private void animateTo(double target) {
		if (animationTimer != null && animationTimer.isRunning())
			animationTimer.stop();

		double start = progress;
		double delta = target - start;
		int steps = Math.max(1, ANIMATION_TOTAL_MS / ANIMATION_STEP_MS);
		int[] step = { 0 };

		animationTimer = new Timer(ANIMATION_STEP_MS, null);
		animationTimer.addActionListener(e -> {
			step[0]++;
			double t = Math.min(1.0, step[0] / (double) steps);
			double eased = 1 - Math.pow(1 - t, 2); // ease-out: fast start, gentle settle
			progress = start + delta * eased;
			layoutChildren();
			if (t >= 1.0) {
				progress = target;
				layoutChildren();
				animationTimer.stop();
			}
		});
		animationTimer.start();
	}

	private void layoutChildren() {
		int width = getWidth();
		int height = getHeight();
		int extent = contentExtent();
		int visible = (int) Math.round(progress * extent);
		boolean reflow = strategy == Strategy.REFLOW;

		switch (edge) {
		case EAST -> {
			underneath.setBounds(0, 0, reflow ? Math.max(0, width - visible) : width, height);
			int contentX = width - visible;
			content.setBounds(contentX, 0, extent, height);
			handle.setBounds(contentX - HANDLE_THICKNESS, 0, HANDLE_THICKNESS, height);
		}
		case WEST -> {
			int underneathWidth = reflow ? Math.max(0, width - visible) : width;
			underneath.setBounds(reflow ? visible : 0, 0, underneathWidth, height);
			int contentX = visible - extent;
			content.setBounds(contentX, 0, extent, height);
			handle.setBounds(visible, 0, HANDLE_THICKNESS, height);
		}
		case SOUTH -> {
			underneath.setBounds(0, 0, width, reflow ? Math.max(0, height - visible) : height);
			int contentY = height - visible;
			content.setBounds(0, contentY, width, extent);
			handle.setBounds(0, contentY - HANDLE_THICKNESS, width, HANDLE_THICKNESS);
		}
		case NORTH -> {
			int underneathHeight = reflow ? Math.max(0, height - visible) : height;
			underneath.setBounds(0, reflow ? visible : 0, width, underneathHeight);
			int contentY = visible - extent;
			content.setBounds(0, contentY, width, extent);
			handle.setBounds(0, visible, width, HANDLE_THICKNESS);
		}
		}

		if (reflow)
			underneath.validate();
	}

	@Override
	public void doLayout() {
		layoutChildren();
	}

	@Override
	public Dimension getPreferredSize() {
		return underneath.getPreferredSize();
	}

	@Override
	public void addNotify() {
		super.addNotify();
		// the first layout pass can otherwise run before this component has a
		// real size (e.g. before the enclosing window's first pack/validate)
		SwingUtilities.invokeLater(this::layoutChildren);
	}

	@Override
	public void handleThemeChange(VisualizationTheme oldTheme, VisualizationTheme newTheme) {
		this.currentTheme = newTheme;
		applyTheme(newTheme);
	}

	@Override
	public void applyTheme(VisualizationTheme theme) {
		handle.setBackground(theme.getBackgroundColor());
		handle.repaint();
	}
}
