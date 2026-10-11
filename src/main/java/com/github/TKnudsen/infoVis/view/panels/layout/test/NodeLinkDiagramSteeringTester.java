package com.github.TKnudsen.infoVis.view.panels.layout.test;

import java.awt.Color;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.infoVis.view.frames.SVGFrame;
import com.github.TKnudsen.infoVis.view.frames.SVGFrameTools;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.string.StringPainter;
import com.github.TKnudsen.infoVis.view.panels.layout.NodeLinkDiagram;
import com.github.TKnudsen.infoVis.view.panels.layout.NodeLinkDiagramPanel;
import com.github.TKnudsen.infoVis.view.panels.layout.edge.EdgeDrawerPresets;

import de.javagl.selection.SelectionModels;

/**
 * Standalone interactive demo of {@link NodeLinkDiagramPanel}: the same node
 * set/edges as {@link NodeLinkDiagramTester}, wrapped in the same generic
 * shell {@code relation-discovery}'s {@code BinGraphLayoutPanel} builds on --
 * a draggable split between the diagram and the {@code LayoutSteeringPanel}
 * at the bottom, plus the top control row (start/pause, extend/collapse
 * controls, show forces). Built here purely from generic infoVis pieces to
 * verify the shell works standalone, independent of any Bin-specific code.
 *
 * @version 2.0
 * @since 2026
 */
public class NodeLinkDiagramSteeringTester {

	private static final int NODE_COUNT = 12;

	public static void main(String[] args) {
		List<String> nodes = new ArrayList<>();
		for (int i = 0; i < NODE_COUNT; i++)
			nodes.add("N" + i);

		Random random = new Random(42);
		Map<String, Point2D> initialPositions = new HashMap<>();
		for (String node : nodes)
			initialPositions.put(node, new Point2D.Double(random.nextDouble(), random.nextDouble()));

		NodeLinkDiagram<String> diagram = new NodeLinkDiagram<>(nodes, initialPositions::get,
				NodeLinkDiagramSteeringTester::createPainter, NodeLinkDiagramSteeringTester::edgeWeight,
				SelectionModels.create(), SelectionModels.create());

		double referenceSize = Math.min(diagram.getWorldWidth(), diagram.getWorldHeight());
		diagram.setEdgeDrawer(EdgeDrawerPresets.create(EdgeDrawerPresets.CURVED_ARROW_LABELS, referenceSize));
		diagram.setDrawEdges(true);

		NodeLinkDiagramPanel<String> panel = new NodeLinkDiagramPanel<>(diagram);

		JComboBox<String> edgeStyleComboBox = new JComboBox<>(EdgeDrawerPresets.NAMES);
		edgeStyleComboBox.setSelectedItem(EdgeDrawerPresets.CURVED_ARROW_LABELS);
		edgeStyleComboBox.addActionListener(e -> diagram
				.setEdgeDrawer(EdgeDrawerPresets.create((String) edgeStyleComboBox.getSelectedItem(), referenceSize)));

		JPanel edgeStylePanel = new JPanel();
		edgeStylePanel.add(edgeStyleComboBox);
		panel.addControl(edgeStylePanel, "Edge Style");

		SwingUtilities.invokeLater(() -> {
			SVGFrame frame = SVGFrameTools.dropSVGFrame(panel, "NodeLinkDiagram + Steering", 900, 800);
			// the window uses DISPOSE_ON_CLOSE (so other demo windows in the same JVM
			// aren't killed by closing this one), but NodeLinkDiagramPanel's own
			// declutter-physics thread (javagl's TaskRunner) is NOT a daemon thread --
			// without this, it keeps running (and the JVM alive) forever after the
			// window closes
			frame.addWindowListener(new WindowAdapter() {
				@Override
				public void windowClosing(WindowEvent e) {
					panel.dispose();
				}
			});
		});
	}

	private static ChartPainter createPainter(String node) {
		StringPainter painter = new StringPainter(node);
		painter.setRectangle(new Rectangle2D.Double(0, 0, 50, 26));
		painter.setBackgroundPaint(Color.DARK_GRAY);
		painter.setBorderPaint(Color.LIGHT_GRAY);
		painter.setFontColor(Color.WHITE);
		painter.setDrawOutline(true);
		return painter;
	}

	/** Weight decays with the numeric distance between labels, so "close" nodes attract via their edge. */
	private static double edgeWeight(String a, String b) {
		int indexA = Integer.parseInt(a.substring(1));
		int indexB = Integer.parseInt(b.substring(1));
		int distance = Math.abs(indexA - indexB);
		return distance <= 2 ? 1.0 / (1 + distance) : 0.0;
	}
}
