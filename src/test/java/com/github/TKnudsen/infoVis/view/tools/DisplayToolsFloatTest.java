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
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Consumer;

import org.junit.Test;

/**
 * Checks float geometry against established rendering for exactly representable
 * coordinates, compatibility annotations, and temporary graphics state handling.
 *
 * @version 1.0
 * @since 2026-10-16
 */
@SuppressWarnings("deprecation")
public class DisplayToolsFloatTest {

	/** Verifies radius, path, rounded geometry and angle semantics in both modes. */
	@Test
	public void floatGeometryMatchesExistingRendering() {
		for (boolean antialias : new boolean[] { false, true }) {
			for (boolean fill : new boolean[] { false, true }) {
				compare(antialias,
						g -> DisplayTools.drawPoint(g, 24.25d, 25.5d, 8.75d, fill),
						g -> DisplayTools.drawPoint(g, 24.25f, 25.5f, 8.75f, fill));
				compare(antialias,
						g -> DisplayTools.drawPoint(g, 24.25d, 25.5d, 8.75d, Color.RED, fill),
						g -> DisplayTools.drawPoint(g, 24.25f, 25.5f, 8.75f, Color.RED, fill));
				for (boolean closed : new boolean[] { false, true }) {
					compare(antialias,
							g -> DisplayTools.drawPath(g, new double[] { 10.25, 42.5, 20.75 },
									new double[] { 12.5, 18.25, 45.75 }, closed, fill),
							g -> DisplayTools.drawPath(g, new float[] { 10.25f, 42.5f, 20.75f },
									new float[] { 12.5f, 18.25f, 45.75f }, closed, fill));
				}
			}
			Rectangle2D rect = new Rectangle2D.Float(12.25f, 14.5f, 35.75f, 24.25f);
			compare(antialias,
					g -> DisplayTools.drawCube(g, rect, 6.25d, 8.5d, Color.RED, new BasicStroke(2f), Color.BLUE),
					g -> DisplayTools.drawCube(g, rect, 6.25f, 8.5f, Color.RED, new BasicStroke(2f), Color.BLUE));
			compare(antialias, g -> DisplayTools.drawRotatedString(g, "Pose", 15f, 22f, 0.125d),
					g -> DisplayTools.drawRotatedString(g, "Pose", 15f, 22f, 0.125f));
			compare(antialias, g -> DisplayTools.drawRectangle(g, rect),
					g -> DisplayTools.drawRectangle(g, 12.25f, 14.5f, 35.75f, 24.25f));
			compare(antialias, g -> DisplayTools.fillRectangle(g, rect),
					g -> DisplayTools.fillRectangle(g, 12.25f, 14.5f, 35.75f, 24.25f));
			compare(antialias,
					g -> DisplayTools.drawLine(g, Float.valueOf(10.25f), Float.valueOf(12.5f),
							Float.valueOf(40.75f), Float.valueOf(32.25f), 2f, Color.RED),
					g -> DisplayTools.drawLine(g, 10.25f, 12.5f, 40.75f, 32.25f, 2f, Color.RED));
		}
	}

	/** Verifies open paths, array-prefix handling and fill-only behavior. */
	@Test
	public void pathContractsRemainExplicit() {
		float[] x = { 10f, 40f, 40f };
		float[] y = { 10f, 10f, 40f };
		compare(false, g -> DisplayTools.drawPath(g, x, y, false, false),
				g -> DisplayTools.drawPolyline(g, x, y));
		compare(false, g -> DisplayTools.drawPath(g, x, y, false, false),
				g -> DisplayTools.drawPath(g, new float[] { 10f, 40f, 40f, 60f }, y, false, false));
		BufferedImage image = render(false, g -> {
			g.setStroke(new BasicStroke(8f));
			DisplayTools.drawPath(g, x, y, true, true);
		});
		assertEquals("Filling must not also stroke beyond the boundary", 0, image.getRGB(25, 7));
		assertTrue("Triangle interior must be filled", image.getRGB(30, 20) != 0);
		compare(false, g -> { }, g -> {
			DisplayTools.drawPath(g, (float[]) null, y, false, false);
			DisplayTools.drawPolyline(g, new float[] { 1f }, new float[] { 1f });
		});
	}

	/** Verifies paint, stroke and transform restoration, including render failure. */
	@Test
	public void temporaryStateIsRestored() {
		BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			Paint paint = Color.GREEN;
			Stroke stroke = new BasicStroke(3f);
			g.setPaint(paint);
			g.setStroke(stroke);
			g.translate(2.25, 3.5);
			AffineTransform transform = g.getTransform();
			DisplayTools.drawPoint(g, 20f, 20f, 4f, Color.RED, true);
			DisplayTools.drawLine(g, 5f, 5f, 40f, 30f, 2f, Color.RED);
			DisplayTools.drawCube(g, new Rectangle2D.Float(5f, 5f, 30f, 20f), 4f, 4f,
					Color.RED, new BasicStroke(2f), Color.BLUE);
			DisplayTools.drawRoundRect(g, 5.25f, 5.5f, 30.5f, 20.25f, 4f, 4f, Color.RED, true,
					new BasicStroke(2f));
			DisplayTools.drawRotatedString(g, "Pose", 10f, 20f, 0.25f);
			assertSame(paint, g.getPaint());
			assertSame(stroke, g.getStroke());
			assertEquals(transform, g.getTransform());
			assertThrows(IllegalStateException.class,
					() -> DisplayTools.drawPoint(g, 20f, 20f, 4f, new FailingPaint(), true));
			assertSame(paint, g.getPaint());
			assertSame(stroke, g.getStroke());
			assertEquals(transform, g.getTransform());
		} finally {
			g.dispose();
		}
	}

	/** Existing double signatures stay callable and guide callers to float APIs. */
	@Test
	public void doubleSignaturesAreRetainedAndDeprecated() {
		int count = 0;
		for (Method method : DisplayTools.class.getDeclaredMethods()) {
			if (java.lang.reflect.Modifier.isPublic(method.getModifiers())
					&& Arrays.stream(method.getParameterTypes()).anyMatch(t -> t == double.class || t == double[].class)) {
				assertTrue(method.toString(), method.isAnnotationPresent(Deprecated.class));
				count++;
			}
		}
		assertEquals(6, count);
	}

	private static void compare(boolean antialias, Consumer<Graphics2D> expected, Consumer<Graphics2D> actual) {
		BufferedImage first = render(antialias, expected);
		BufferedImage second = render(antialias, actual);
		for (int y = 0; y < first.getHeight(); y++) {
			for (int x = 0; x < first.getWidth(); x++) {
				assertEquals("Pixel " + x + ", " + y + ", antialias=" + antialias,
						first.getRGB(x, y), second.getRGB(x, y));
			}
		}
	}

	private static BufferedImage render(boolean antialias, Consumer<Graphics2D> operation) {
		BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
					antialias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
			g.setPaint(Color.BLACK);
			g.setStroke(new BasicStroke(1f));
			operation.accept(g);
		} finally {
			g.dispose();
		}
		return image;
	}

	private static final class FailingPaint implements Paint {
		@Override
		public PaintContext createContext(ColorModel model, Rectangle deviceBounds, Rectangle2D userBounds,
				AffineTransform transform, RenderingHints hints) {
			throw new IllegalStateException("Intentional rendering failure");
		}

		@Override
		public int getTransparency() {
			return Transparency.OPAQUE;
		}
	}
}
