package com.github.TKnudsen.infoVis.view.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import org.junit.Test;

/**
 * Verifies preset transitions, text quality, unrelated hints and context scoping.
 * Tests the requested hint contract without assuming a renderer honors all hints.
 *
 * @version 1.0
 * @since 2026-10-16
 */
public class DisplayToolsRenderingHintsTest {

	private static final RenderingHints.Key CUSTOM_HINT = new RenderingHints.Key(913740) {
		@Override
		public boolean isCompatibleValue(Object value) {
			return value instanceof String;
		}
	};

	/** Quality must antialias text and retain accurate fractional geometry. */
	@Test
	public void qualityRequestsConsistentRendering() {
		Graphics2D g = graphics();
		try {
			DisplayTools.setRenderingHintsForMaximumSpeed(g);
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			assertSame(RenderingHints.VALUE_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
			assertSame(RenderingHints.VALUE_TEXT_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING));
			assertSame(RenderingHints.VALUE_FRACTIONALMETRICS_ON, g.getRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS));
			assertSame(RenderingHints.VALUE_INTERPOLATION_BICUBIC, g.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
			assertSame(RenderingHints.VALUE_STROKE_PURE, g.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL));
			assertSame(RenderingHints.VALUE_RENDER_QUALITY, g.getRenderingHint(RenderingHints.KEY_RENDERING));
			assertSame(RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY,
					g.getRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION));
			assertSame(RenderingHints.VALUE_COLOR_RENDER_QUALITY, g.getRenderingHint(RenderingHints.KEY_COLOR_RENDERING));
			assertSame(RenderingHints.VALUE_DITHER_ENABLE, g.getRenderingHint(RenderingHints.KEY_DITHERING));
			RenderingHints first = g.getRenderingHints();
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			assertEquals(first, g.getRenderingHints());
		} finally {
			g.dispose();
		}
	}

	/** Recommended quality retains smooth geometry/text and reduces image cost. */
	@Test
	public void recommendedQualityChangesOnlyImageInterpolation() {
		Graphics2D g = graphics();
		try {
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			RenderingHints expected = g.getRenderingHints();
			expected.put(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			DisplayTools.setRenderingHintsForQuality(g);
			assertEquals(expected, g.getRenderingHints());
			assertSame(RenderingHints.VALUE_TEXT_ANTIALIAS_ON,
					g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING));
			assertSame(RenderingHints.VALUE_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			assertSame(RenderingHints.VALUE_INTERPOLATION_BICUBIC,
					g.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
			DisplayTools.setRenderingHintsForQuality(null);
		} finally {
			g.dispose();
		}
	}

	/** Speed must replace quality choices consistently, including text metrics. */
	@Test
	public void speedReplacesQualitySettings() {
		Graphics2D g = graphics();
		try {
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			DisplayTools.setRenderingHintsForMaximumSpeed(g);
			assertSame(RenderingHints.VALUE_ANTIALIAS_OFF, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
			assertSame(RenderingHints.VALUE_TEXT_ANTIALIAS_OFF, g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING));
			assertSame(RenderingHints.VALUE_FRACTIONALMETRICS_OFF, g.getRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS));
			assertSame(RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
					g.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
			assertSame(RenderingHints.VALUE_STROKE_DEFAULT, g.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL));
			assertSame(RenderingHints.VALUE_RENDER_SPEED, g.getRenderingHint(RenderingHints.KEY_RENDERING));
			assertSame(RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED,
					g.getRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION));
			assertSame(RenderingHints.VALUE_COLOR_RENDER_SPEED, g.getRenderingHint(RenderingHints.KEY_COLOR_RENDERING));
			assertSame(RenderingHints.VALUE_DITHER_DISABLE, g.getRenderingHint(RenderingHints.KEY_DITHERING));
		} finally {
			g.dispose();
		}
	}

	/** Presets merge hints and preserve all other graphics context attributes. */
	@Test
	public void preservesUnrelatedHintsAndDrawingState() {
		Graphics2D g = graphics();
		try {
			g.setRenderingHint(CUSTOM_HINT, "retained");
			g.setRenderingHint(RenderingHints.KEY_TEXT_LCD_CONTRAST, 180);
			g.setRenderingHint(RenderingHints.KEY_RESOLUTION_VARIANT, RenderingHints.VALUE_RESOLUTION_VARIANT_SIZE_FIT);
			g.setPaint(Color.BLUE);
			BasicStroke stroke = new BasicStroke(2.5f);
			Font font = new Font(Font.SERIF, Font.BOLD, 14);
			g.setStroke(stroke);
			g.setFont(font);
			g.setComposite(AlphaComposite.Src);
			g.setBackground(Color.YELLOW);
			g.translate(1.25, 2.5);
			g.clipRect(2, 3, 20, 21);
			AffineTransform transform = g.getTransform();
			var clip = g.getClip().getBounds2D();
			for (int preset : new int[] { 0, 1, 2, 0 }) {
				if (preset == 0) {
					DisplayTools.setRenderingHintsForQuality(g);
				} else if (preset == 1) {
					DisplayTools.setRenderingHintsForMaximumQuality(g);
				} else {
					DisplayTools.setRenderingHintsForMaximumSpeed(g);
				}
				assertEquals("retained", g.getRenderingHint(CUSTOM_HINT));
				assertEquals(180, g.getRenderingHint(RenderingHints.KEY_TEXT_LCD_CONTRAST));
				assertSame(RenderingHints.VALUE_RESOLUTION_VARIANT_SIZE_FIT,
						g.getRenderingHint(RenderingHints.KEY_RESOLUTION_VARIANT));
				assertSame(Color.BLUE, g.getPaint());
				assertSame(stroke, g.getStroke());
				assertSame(font, g.getFont());
				assertEquals(AlphaComposite.Src, g.getComposite());
				assertEquals(Color.YELLOW, g.getBackground());
				assertEquals(transform, g.getTransform());
				assertEquals(clip, g.getClip().getBounds2D());
			}
		} finally {
			g.dispose();
		}
	}

	/** A child context scopes a preset without changing the parent's settings. */
	@Test
	public void childContextKeepsParentHintsIndependent() {
		Graphics2D parent = graphics();
		try {
			DisplayTools.setRenderingHintsForMaximumSpeed(parent);
			RenderingHints original = parent.getRenderingHints();
			Graphics2D child = (Graphics2D) parent.create();
			try {
				DisplayTools.setRenderingHintsForMaximumQuality(child);
				assertNotEquals(original, child.getRenderingHints());
				assertEquals(original, parent.getRenderingHints());
			} finally {
				child.dispose();
			}
			assertEquals(original, parent.getRenderingHints());
			DisplayTools.setRenderingHintsForMaximumQuality(null);
			DisplayTools.setRenderingHintsForMaximumSpeed(null);
		} finally {
			parent.dispose();
		}
	}

	private static Graphics2D graphics() {
		return new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB).createGraphics();
	}
}
