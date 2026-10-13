package com.github.TKnudsen.infoVis.view.panels.layout.edge;

import static org.junit.Assert.*;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import org.junit.Test;
import com.github.TKnudsen.infoVis.view.ui.themes.VisualizationThemeManager;

/**
 * Verifies plain-line rendering and graphics-state restoration for edge presets.
 *
 * @version 1.00
 * @since 2026
 */
public class EdgeDrawerPresetsTest {
    @Test
    public void plainLineHasNoArrowheadAndKeepsEndpoints() {
        var image = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            var drawer = EdgeDrawerPresets.<String>create(EdgeDrawerPresets.PLAIN_LINE, 100);
            drawer.setOffsetRatio(0);
            drawer.setStrokeWidth(1);
            drawer.draw(graphics, "a", new Rectangle2D.Double(10, 40, 0, 0),
                    "b", new Rectangle2D.Double(100, 40, 0, 0), 1,
                    VisualizationThemeManager.getInstance().getTheme());
            assertTrue((image.getRGB(20, 40) >>> 24) > 0);
            assertTrue((image.getRGB(99, 40) >>> 24) > 0);
            assertEquals(0, image.getRGB(95, 36) >>> 24);
            drawer.setCurvature(0.25);
            drawer.draw(graphics, "a", new Rectangle2D.Double(10, 40, 0, 0),
                    "b", new Rectangle2D.Double(100, 40, 0, 0), 1,
                    VisualizationThemeManager.getInstance().getTheme());
            assertTrue((image.getRGB(55, 29) >>> 24) > 0);
        } finally { graphics.dispose(); }
    }

    @Test
    public void invalidArrowStillThrowsAndRestoresStroke() {
        var graphics = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            var previous = new BasicStroke(3);
            graphics.setStroke(previous);
            graphics.setColor(Color.BLACK);
            var drawer = EdgeDrawerPresets.<String>create(EdgeDrawerPresets.CURVED_ARROW, 100);
            drawer.setArrowLengthRatio(-1);
            assertThrows(IllegalArgumentException.class, () -> drawer.draw(graphics,
                    "a", new Rectangle2D.Double(10, 40, 0, 0), "b", new Rectangle2D.Double(100, 40, 0, 0),
                    1, VisualizationThemeManager.getInstance().getTheme()));
            assertSame(previous, graphics.getStroke());
        } finally { graphics.dispose(); }
    }
}
