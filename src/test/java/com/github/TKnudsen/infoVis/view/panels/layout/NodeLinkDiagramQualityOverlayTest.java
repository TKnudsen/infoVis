package com.github.TKnudsen.infoVis.view.panels.layout;

import static org.junit.Assert.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.awt.geom.Rectangle2D;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * Verifies optional quality text rendering and hiding on an empty diagram.
 *
 * @version 1.00
 * @since 2026
 */
public class NodeLinkDiagramQualityOverlayTest {
    @Test
    public void qualityReadoutPaintsInUpperRightAndCanBeHidden() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var diagram = new NodeLinkDiagram<String>(List.of(), node -> null, node -> null, null, de.javagl.selection.SelectionModels.create(), de.javagl.selection.SelectionModels.create());
            try {
                diagram.setSize(500, 250);
                var plain = render(diagram);
                diagram.setQualityAssessmentText("Quality assessment\nNodes: 0");
                assertEquals("Quality assessment\nNodes: 0", diagram.getQualityAssessmentText());
                var overlay = render(diagram);
                int changed = 0;
                for (int y = 0; y < 250; y++) for (int x = 0; x < 500; x++)
                    if (plain.getRGB(x, y) != overlay.getRGB(x, y)) {
                        changed++;
                        assertTrue("Overlay stays in upper-right area", x > 250 && y < 100);
                    }
                assertTrue("Text changes rendered pixels", changed > 0);
                diagram.setQualityAssessmentText(null);
                var hidden = render(diagram);
                for (int y = 0; y < 250; y++) for (int x = 0; x < 500; x++)
                    assertEquals(plain.getRGB(x, y), hidden.getRGB(x, y));
            } finally { diagram.dispose(); }
        });
    }

    @Test
    public void measuresBoundsAndHopDistancesWithExplicitUnits() {
        var graph = Map.<String, Map<String, Double>>of(
                "a", Map.of("b", 1.0), "b", Map.of("a", 1.0, "c", 1.0), "c", Map.of("b", 1.0));
        var points = Map.of("a", new Double[] {0.0, 0.0}, "b", new Double[] {1.0, 0.0},
                "c", new Double[] {2.0, 0.0});
        var bounds = List.<Rectangle2D>of(new Rectangle2D.Double(0, 0, 2, 2),
                new Rectangle2D.Double(1, 0, 2, 2), new Rectangle2D.Double(3, 0, 2, 2));
        String text = NodeLinkDiagram.measureQuality(new NodeLinkDiagram.QualitySnapshot(graph, points, bounds, 5, 2));
        assertTrue(text.contains("\u2191 Nodes: 3\n\u2191 Edges: 2"));
        assertTrue(text.contains("\u2193 Node overlaps: 1"));
        assertTrue(text.contains("Edge crossings: 0"));
        assertTrue(text.contains("\u2191 Topology preservation (r): 1.000"));
        assertTrue(text.contains("Target deviation (world units): 5.0"));
        assertTrue(text.contains("Node movement (world units/s): 2.0"));
    }

    @Test
    public void undefinedMetricsHaveNoMisleadingZero() {
        String text = NodeLinkDiagram.measureQuality(new NodeLinkDiagram.QualitySnapshot(
                Map.of("a", Map.of()), Map.of("a", new Double[] {0.0, 0.0}),
                List.of(new Rectangle2D.Double(0, 0, 1, 1)), Double.NaN, Double.NaN));
        assertTrue(text.contains("Topology preservation (r): NA"));
        assertTrue(text.contains("Target deviation (world units): NA"));
        assertTrue(text.contains("Node movement (world units/s): NA"));
    }

    @Test
    public void genericPanelCheckboxEnablesAndHidesReadout() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var diagram = new NodeLinkDiagram<String>(List.of(), node -> null, node -> null, null,
                    de.javagl.selection.SelectionModels.create(), de.javagl.selection.SelectionModels.create());
            var panel = new NodeLinkDiagramPanel<>(diagram);
            try {
                JCheckBox checkbox = null;
                for (var child : ((JPanel) panel.getComponent(0)).getComponents())
                    if (child instanceof JCheckBox candidate && candidate.getText().equals("Quality assessment"))
                        checkbox = candidate;
                assertNotNull(checkbox);
                assertFalse(diagram.isQualityAssessmentEnabled());
                checkbox.doClick();
                assertTrue(diagram.isQualityAssessmentEnabled());
                assertNotNull(diagram.getQualityAssessmentText());
                String[] pending = diagram.getQualityAssessmentText().split("\\n");
                assertEquals("Heading and all seven criteria stay visible", 8, pending.length);
                for (int i = 1; i < pending.length; i++) assertTrue(pending[i].endsWith(": NA"));
                checkbox.doClick();
                assertFalse(diagram.isQualityAssessmentEnabled());
                assertNull(diagram.getQualityAssessmentText());
            } finally { panel.dispose(); }
        });
    }

    private static BufferedImage render(NodeLinkDiagram<?> diagram) {
        var image = new BufferedImage(500, 250, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try { diagram.paintComponent(graphics); }
        finally { graphics.dispose(); }
        return image;
    }
}
