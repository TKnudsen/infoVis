package com.github.TKnudsen.infoVis.view.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.PaintContext;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.util.function.Consumer;

import org.junit.Test;

/**
 * Verifies arrow orientation, shape compatibility, validation and graphics state.
 * A fixed geometry reference covers both raster modes, including tiny rounding
 * differences at path boundaries from single-precision arithmetic.
 *
 * @version 1.0
 * @since 2026-10-16
 */
public class DisplayToolsArrowTest {

	private String context = "";

	/** Checks head and shaft geometry across rotations, sizes and stroke types. */
	@Test
	public void headsAndShaftsMatchReference() {
		BasicStroke delegate = new BasicStroke(2f);
		Stroke custom = delegate::createStrokedShape;
		for (boolean aa : new boolean[] { false, true }) {
			for (Stroke stroke : new Stroke[] { new BasicStroke(1f), new BasicStroke(3f), custom }) {
				for (float angle : new float[] { -180f, -90f, 0f, 45f, 90f, 135f, 359.5f }) {
					for (float length : new float[] { 4f, 12f, 26f }) {
						for (float ratio : new float[] { 0.25f, 0.5f, 1f }) {
							compare(aa, stroke,
									g -> ArrowRenderingReference.drawArrow(g, 64.25f, 64.5f, length, ratio, angle),
									g -> DisplayTools.drawArrow(g, 64.25f, 64.5f, length, ratio, angle));
							compare(aa, stroke,
									g -> ArrowRenderingReference.drawArrow(g, 64.25f, 64.5f, length, ratio, angle, 32f),
									g -> DisplayTools.drawArrow(g, 64.25f, 64.5f, length, ratio, angle, 32f));
						}
					}
				}
			}
		}
	}

	/** Checks positive/negative curvature, endpoint directions and coincident ends. */
	@Test
	public void curvedArrowsMatchReference() {
		BasicStroke delegate = new BasicStroke(2f);
		for (boolean aa : new boolean[] { false, true }) {
			for (Stroke stroke : new Stroke[] { new BasicStroke(1f), new BasicStroke(3f), delegate::createStrokedShape }) {
				for (float dx : new float[] { -25f, 0f, 25f }) {
					for (float dy : new float[] { -25f, 0f, 25f }) {
						for (float curve : new float[] { -0.4f, 0f, 0.4f }) {
							for (float ratio : new float[] { 0.25f, 0.5f, 1f }) {
								String label = dx == 0 ? "Pose" : null;
								context = "dx=" + dx + ", dy=" + dy + ", curve=" + curve + ", ratio=" + ratio + ", stroke=" + stroke;
								compare(aa, stroke,
										g -> ArrowRenderingReference.drawCurvedArrow(g, 64f, 64f, 64f + dx,
												64f + dy, curve, 8f, ratio, label),
										g -> DisplayTools.drawCurvedArrow(g, 64f, 64f, 64f + dx,
												64f + dy, curve, 8f, ratio, label));
							}
						}
					}
				}
			}
		}
	}

	/** Invalid head geometry is rejected before rendering or state mutation. */
	@Test
	public void validationAndNullBehaviorRemainStable() {
		BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			for (float invalid : new float[] { 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY }) {
				assertThrows(IllegalArgumentException.class,
						() -> DisplayTools.drawArrow(g, 64f, 64f, invalid, 0.5f, 0f));
				assertThrows(IllegalArgumentException.class,
						() -> DisplayTools.drawArrow(g, 64f, 64f, 8f, invalid, 0f, 20f));
				assertThrows(IllegalArgumentException.class,
						() -> DisplayTools.drawCurvedArrow(g, 20f, 20f, 64f, 64f, 0.2f, 8f, invalid, null));
			}
			for (int y = 0; y < 128; y++) {
				for (int x = 0; x < 128; x++) {
					assertEquals(0, image.getRGB(x, y));
				}
			}
			DisplayTools.drawArrow(null, 0f, 0f, 0f, 0f, 0f);
			DisplayTools.drawArrow(null, 0f, 0f, 0f, 0f, 0f, 0f);
			DisplayTools.drawCurvedArrow(null, 0f, 0f, 0f, 0f, 0f, 0f, 0f, null);
		} finally {
			g.dispose();
		}
	}

	/** Both successful and failed rendering preserve stroke, paint and transform. */
	@Test
	public void graphicsStateSurvivesRenderingFailure() {
		BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			Stroke stroke = new BasicStroke(2f);
			g.setStroke(stroke);
			g.setPaint(Color.RED);
			g.translate(1.25, 2.5);
			AffineTransform transform = g.getTransform();
			DisplayTools.drawCurvedArrow(g, 20f, 20f, 64f, 64f, 0.2f, 8f, 0.5f, "Pose");
			assertSame(stroke, g.getStroke());
			assertSame(Color.RED, g.getPaint());
			assertEquals(transform, g.getTransform());
			Paint paint = new FailingPaint();
			g.setPaint(paint);
			assertThrows(IllegalStateException.class,
					() -> DisplayTools.drawCurvedArrow(g, 20f, 20f, 64f, 64f, 0.2f, 8f, 0.5f, null));
			assertSame(stroke, g.getStroke());
			assertSame(paint, g.getPaint());
			assertEquals(transform, g.getTransform());
		} finally {
			g.dispose();
		}
	}

	private void compare(boolean aa, Stroke stroke, Consumer<Graphics2D> reference,
			Consumer<Graphics2D> candidate) {
		BufferedImage expected = render(aa, stroke, reference);
		BufferedImage actual = render(aa, stroke, candidate);
		long difference = 0;
		long ink = 0;
		for (int y = 0; y < 128; y++) {
			for (int x = 0; x < 128; x++) {
				int before = expected.getRGB(x, y) >>> 24;
				int after = actual.getRGB(x, y) >>> 24;
				difference += Math.abs(before - after);
				ink += before;
			}
		}
		assertTrue("Arrow must produce visible output", ink > 0);
		// Float rotation can move up to two fully covered boundary pixels on tiny heads.
		assertTrue(context + ": coverage difference " + difference + " / " + ink + ", antialias=" + aa,
				difference <= Math.max(510, ink * 0.02));
	}

	private static BufferedImage render(boolean aa, Stroke stroke, Consumer<Graphics2D> operation) {
		BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			g.setStroke(stroke);
			g.setPaint(Color.BLACK);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
					aa ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
			operation.accept(g);
		} finally {
			g.dispose();
		}
		return image;
	}

	private static final class FailingPaint implements Paint {
		@Override
		public PaintContext createContext(ColorModel model, Rectangle device, Rectangle2D user,
				AffineTransform transform, RenderingHints hints) {
			throw new IllegalStateException("Intentional render failure");
		}

		@Override
		public int getTransparency() {
			return Transparency.OPAQUE;
		}
	}
}
