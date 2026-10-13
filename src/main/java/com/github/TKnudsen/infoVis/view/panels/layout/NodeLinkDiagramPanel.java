package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.BorderLayout;
import java.util.Objects;
import java.util.logging.Logger;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationTheme;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeHandler;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager.Subscription;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeUtils;

/**
 * Generic chrome around a {@link NodeLinkDiagram}: a top control row
 * (start/pause, and the {@link LayoutSteeringPanel}'s own extend/collapse
 * toggle), a draggable {@link JSplitPane} between the diagram and its
 * steering panel, theming, and a slot for additional caller-supplied
 * controls ({@link #addControl(JPanel, String)}) -- the same shell {@code
 * relation-discovery}'s {@code BinGraphLayoutPanel} used to hand-roll
 * entirely for {@code Bin}-specific nodes, generalized here since none of it
 * is actually {@code Bin}-specific.
 *
 * <p>
 * <b>Does NOT:</b> impose a title/border (the caller styles that, since
 * "what this view is called" is domain-specific), or add any
 * domain-specific controls beyond start/pause/extend (use {@link
 * #addControl(JPanel, String)} for those, as {@code BinGraphLayoutPanel}
 * does for its "Size of Bins"/"Bin Interestingness" sliders).
 * </p>
 *
 * @param <T> the diagram's node type
 * @version 1.04
 * @since 2026
 */
public class NodeLinkDiagramPanel<T> extends JPanel implements VisualizationThemeHandler {

	private static final long serialVersionUID = 1L;
	private static final Logger LOGGER = Logger.getLogger(NodeLinkDiagramPanel.class.getName());

	private static final int MINIMUM_DIAGRAM_HEIGHT = 200;

	private final VisualizationThemeManager themeManager;
	private volatile VisualizationTheme currentTheme;
	private Subscription themeSubscription;

	private final NodeLinkDiagram<T> diagram;
	private final LayoutSteeringPanel<T> steeringPanel;

	private JPanel controlPanel;
	private JSplitPane splitPane;

	public NodeLinkDiagramPanel(NodeLinkDiagram<T> diagram) {
		this.diagram = Objects.requireNonNull(diagram, "diagram must not be null");
		this.steeringPanel = new LayoutSteeringPanel<>(diagram);

		this.themeManager = VisualizationThemeManager.getInstance();
		this.currentTheme = themeManager.getTheme();
		this.themeSubscription = themeManager.addThemeChangeListener(this::handleThemeChange);

		initialize();

		applyTheme(currentTheme);

		LOGGER.info("NodeLinkDiagramPanel initialized");
	}

	// ==================== THEME INTEGRATION ====================

	@Override
	public void handleThemeChange(VisualizationTheme oldTheme, VisualizationTheme newTheme) {
		this.currentTheme = newTheme;

		applyTheme(newTheme);
		updateControlPanelStyling(newTheme);
		VisualizationThemeUtils.applyThemeRecursively(controlPanel, newTheme, true);
		VisualizationThemeUtils.applyThemeRecursively(steeringPanel, newTheme, true);
	}

	@Override
	public void applyTheme(VisualizationTheme theme) {
		setBackground(theme.getBackgroundColor());
		steeringPanel.setChartBackground(theme.getBackgroundColor());
	}

	private void updateControlPanelStyling(VisualizationTheme theme) {
		if (controlPanel == null)
			return;

		controlPanel.setBackground(theme.getBackgroundColor());
		controlPanel.revalidate();
		controlPanel.repaint();
	}

	// ==================== INITIALIZATION ====================

	private void initialize() {
		setLayout(new BorderLayout());

		controlPanel = createControlPanel();
		add(controlPanel, BorderLayout.NORTH);

		splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, diagram, steeringPanel);
		splitPane.setResizeWeight(1.0);
		splitPane.setContinuousLayout(true);
		splitPane.setBorder(null);
		add(splitPane, BorderLayout.CENTER);

		steeringPanel.addExtendListener(extended -> updateSplitDividerForSteeringPanel());

		diagram.start();

		SwingUtilities.invokeLater(this::updateSplitDividerForSteeringPanel);
	}

	/**
	 * Moves the split divider so the steering panel's current (collapsed or
	 * extended) preferred height is actually visible, rather than leaving it at
	 * whatever pixel position the user last dragged to -- without this,
	 * extending the steering panel would grow its content but the divider (and
	 * thus the charts) would stay clipped behind the old, smaller divider
	 * position.
	 */
	private void updateSplitDividerForSteeringPanel() {
		if (splitPane.getHeight() <= 0)
			return;

		int preferredBottomHeight = steeringPanel.getPreferredSize().height;
		int dividerLocation = Math.max(MINIMUM_DIAGRAM_HEIGHT,
				splitPane.getHeight() - preferredBottomHeight - splitPane.getDividerSize());
		splitPane.setDividerLocation(dividerLocation);
	}

	private JPanel createControlPanel() {
		JPanel panel = new JPanel();
		panel.setBackground(currentTheme.getBackgroundColor());

		JButton startButton = new JButton(diagram.getTaskRunnerController().getStartAction());
		JToggleButton pauseButton = new JToggleButton(diagram.getTaskRunnerController().getPauseAction());

		JCheckBox showForcesCheckBox = new JCheckBox("Show Forces", diagram.isShowForces());
		showForcesCheckBox.addActionListener(e -> diagram.setShowForces(showForcesCheckBox.isSelected()));

		panel.add(startButton);
		panel.add(pauseButton);
		panel.add(steeringPanel.getExtendButton());
		panel.add(showForcesCheckBox);

		JCheckBox qualityCheckBox = new JCheckBox("Quality assessment", diagram.isQualityAssessmentEnabled());
		qualityCheckBox.setToolTipText("<html>Nodes and edges are descriptive counts; their arrows align the display, not a quality verdict.<br>"
				+ "Overlaps: intersecting node bounds. Crossings: straight centre lines.<br>"
				+ "Topology preservation: correlation between graph-hop and displayed distances (higher is better).<br>"
				+ "Target deviation: lower means closer to requested positions; deviation may help remove overlaps.<br>"
				+ "Movement: lower means nearer to settling; movement is expected during interaction.<br>"
				+ "These indicate separate goals, not an overall quality score. Distances use world units; NA means unavailable or undefined.</html>");
		qualityCheckBox.addActionListener(event -> diagram.setQualityAssessmentEnabled(qualityCheckBox.isSelected()));
		panel.add(qualityCheckBox);


		return panel;
	}

	/**
	 * Adds an additional, caller-supplied control panel (e.g. a domain-specific
	 * slider) to the top control row, themed to match.
	 */
	public void addControl(JPanel panel, String name) {
		Objects.requireNonNull(panel, "Panel cannot be null");

		panel.setBorder(VisualizationThemeUtils.createThemedTitledBorder(name, currentTheme));
		panel.setBackground(currentTheme.getBackgroundColor());

		controlPanel.add(panel);
		controlPanel.revalidate();
		repaint();
	}

	// ==================== CLEANUP ====================

	public void dispose() {
		diagram.stop();
		diagram.dispose();

		if (themeSubscription != null) {
			themeSubscription.close();
			LOGGER.fine("Theme subscription closed");
		}

		LOGGER.info("NodeLinkDiagramPanel disposed");
	}

	// ==================== GETTERS ====================

	public NodeLinkDiagram<T> getDiagram() {
		return diagram;
	}

	public LayoutSteeringPanel<T> getSteeringPanel() {
		return steeringPanel;
	}

	public VisualizationTheme getCurrentTheme() {
		return currentTheme;
	}
}
