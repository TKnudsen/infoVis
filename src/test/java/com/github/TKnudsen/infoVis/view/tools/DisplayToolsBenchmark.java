package com.github.TKnudsen.infoVis.view.tools;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

import javax.imageio.ImageIO;

/**
 * Standalone Java2D benchmark for every public static DisplayTools method.
 * Measures elapsed time, current-thread allocation and JVM-wide GC activity.
 * Inputs, graphics contexts and reports are prepared outside timed loops.
 * Results describe BufferedImage rendering, not on-screen or SVG performance.
 *
 * @version 1.0
 * @since 2026-10-16
 */
@SuppressWarnings("deprecation")
public final class DisplayToolsBenchmark {

	private static final int INPUT_COUNT = 256;
	private static final int SIZE = 256;
	private static final long SEED = 20261016L;
	private static final Stroke STROKE = new BasicStroke(1.5f);
	private static final Font FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
	private static final BufferedImage SCALE_IMAGE = createScaleImage();
	private static volatile Object objectSink;
	private static volatile long pixelSink;

	private DisplayToolsBenchmark() {
	}

	/**
	 * Runs the benchmark. Arguments: output directory, iterations per batch,
	 * warmup batches, measurement batches. Defaults: benchmarks/display-tools,
	 * 20000, 3, 5. Each execution creates a new timestamped subdirectory.
	 *
	 * @param args optional positional benchmark settings
	 * @throws Exception if settings, coverage validation or report writing fails
	 */
	public static void main(String[] args) throws Exception {
		if (args.length > 4) {
			throw new IllegalArgumentException("Expected: [output] [iterations] [warmups] [batches]");
		}
		Path output = Path.of(args.length > 0 ? args[0] : "benchmarks/display-tools");
		int iterations = positive(args, 1, 20000);
		int warmups = positive(args, 2, 3);
		int batches = positive(args, 3, 5);
		run(output, iterations, warmups, batches);
	}

	/**
	 * Reserves a unique run directory, including concurrent starts in the same
	 * millisecond. Existing run contents are never reused or overwritten.
	 */
	static Path createRunDirectory(Path root, String timestamp) throws IOException {
		Files.createDirectories(root);
		for (int suffix = 0; ; suffix++) {
			Path directory = root.resolve(timestamp + (suffix == 0 ? "" : "-" + suffix));
			try {
				return Files.createDirectory(directory);
			} catch (FileAlreadyExistsException e) {
				// Reserve another directory instead of reusing an existing run.
			}
		}
	}

	/** One shared local start timestamp names every report in a run. */
	private record RunOutput(Path directory, String timestamp) {
		Path resolve(String name) {
			return directory.resolve(timestamp + " " + name);
		}
	}

	private static int positive(String[] args, int index, int fallback) {
		int value = args.length > index ? Integer.parseInt(args[index]) : fallback;
		if (value <= 0) {
			throw new IllegalArgumentException("Counts must be positive");
		}
		return value;
	}

	/**
	 * Runs an independently configured experiment and writes UTF-8 CSV reports,
	 * environment metadata and an untimed rendering gallery.
	 */
	static Path run(Path outputRoot, int iterations, int warmups, int batches) throws Exception {
		if (iterations <= 0 || warmups <= 0 || batches <= 0) {
			throw new IllegalArgumentException("Counts must be positive");
		}
		List<Case> cases = cases();
		verifyCoverage(cases);
		String filter = System.getProperty("displayToolsBenchmark.cases", "").trim();
		if (!filter.isEmpty()) {
			List<String> prefixes = Arrays.stream(filter.split(",")).map(String::trim)
					.filter(prefix -> !prefix.isEmpty()).toList();
			cases = cases.stream().filter(c -> prefixes.stream().anyMatch(c.name::startsWith)).toList();
			if (cases.isEmpty()) {
				throw new IllegalArgumentException("No benchmark cases match: " + filter);
			}
		}
		Input[] inputs = inputs();
		Allocation allocation = new Allocation();
		List<GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
		String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss-SSS"));
		RunOutput output = new RunOutput(createRunDirectory(outputRoot, timestamp), timestamp);
		writeMetadata(output, iterations, warmups, batches, allocation.available());
		writeGallery(output, cases, inputs);
		List<String> inventory = new ArrayList<>(List.of("case,method"));
		for (Case c : cases) {
			inventory.add(c.name + ",\"" + (c.method == null ? "harness" : c.method.toGenericString()) + "\"");
		}
		Files.write(output.resolve("cases.csv"), inventory, StandardCharsets.UTF_8);
		List<Result> results = new ArrayList<>();
		for (boolean antialias : new boolean[] { false, true }) {
			for (Case c : cases) {
				BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = image.createGraphics();
				try {
					configure(g, antialias);
					for (int i = 0; i < warmups; i++) {
						prepare(g);
						execute(c, g, inputs, iterations);
						consume(image);
					}
					for (int batch = 0; batch < batches; batch++) {
						prepare(g);
						long gcCount = gc(collectors, false);
						long gcMillis = gc(collectors, true);
						long allocated = allocation.bytes();
						long start = System.nanoTime();
						execute(c, g, inputs, iterations);
						long elapsed = System.nanoTime() - start;
						long after = allocation.bytes();
						long bytes = allocated < 0 || after < 0 ? -1 : after - allocated;
						long gcDelta = delta(gcCount, gc(collectors, false));
						long gcTimeDelta = delta(gcMillis, gc(collectors, true));
						consume(image);
						results.add(new Result(c.name, antialias, batch, iterations, elapsed, bytes,
								gcDelta, gcTimeDelta));
					}
				} finally {
					g.dispose();
				}
				System.out.println((antialias ? "AA on:  " : "AA off: ") + c.name);
			}
		}
		writeResults(output, results);
		System.out.println("Reports: " + output.directory.toAbsolutePath());
		return output.directory;
	}

	private static long delta(long before, long after) {
		return before < 0 || after < 0 ? -1 : after - before;
	}

	private static long gc(List<GarbageCollectorMXBean> collectors, boolean time) {
		long sum = 0;
		for (GarbageCollectorMXBean collector : collectors) {
			long value = time ? collector.getCollectionTime() : collector.getCollectionCount();
			if (value < 0) {
				return -1;
			}
			sum += value;
		}
		return sum;
	}

	private static void execute(Case c, Graphics2D g, Input[] inputs, int iterations) {
		for (int i = 0; i < iterations; i++) {
			c.operation.draw(g, inputs[i & (INPUT_COUNT - 1)]);
		}
	}

	private static void configure(Graphics2D g, boolean antialias) {
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
				antialias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
				antialias ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		g.setFont(FONT);
		switch (System.getProperty("displayToolsBenchmark.preset", "default")) {
		case "default":
			break;
		case "quality":
		case "maximum-quality":
			DisplayTools.setRenderingHintsForMaximumQuality(g);
			break;
		case "quality-bilinear":
		case "balanced":
			DisplayTools.setRenderingHintsForQuality(g);
			break;
		case "speed":
			DisplayTools.setRenderingHintsForMaximumSpeed(g);
			break;
		default:
			throw new IllegalArgumentException("Unknown rendering preset");
		}
	}

	private static void prepare(Graphics2D g) {
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, SIZE, SIZE);
		g.setPaint(Color.DARK_GRAY);
		g.setStroke(STROKE);
	}

	private static void consume(BufferedImage image) {
		long checksum = 0;
		for (int y = 0; y < SIZE; y += 7) {
			for (int x = 0; x < SIZE; x += 7) {
				checksum = 31 * checksum + image.getRGB(x, y);
			}
		}
		pixelSink = checksum;
	}

	/** Builds one opaque image before measurement to exercise interpolation. */
	private static BufferedImage createScaleImage() {
		BufferedImage image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int red = x * 255 / 63;
				int green = y * 255 / 47;
				int blue = ((x / 4 + y / 4) & 1) == 0 ? 32 : 224;
				image.setRGB(x, y, 0xff000000 | (red << 16) | (green << 8) | blue);
			}
		}
		return image;
	}

	private static Input[] inputs() {
		Random random = new Random(SEED);
		Input[] inputs = new Input[INPUT_COUNT];
		for (int i = 0; i < inputs.length; i++) {
			inputs[i] = new Input(random, i);
		}
		return inputs;
	}

	private static List<Case> cases() {
		List<Case> cases = new ArrayList<>();
		cases.add(new Case("baseline", null, (g, p) -> { }));
		add(cases, "getFont", "getFont",
				new Class<?>[] {},
				(g, p) -> objectSink = DisplayTools.getFont());
		add(cases, "getDashPattern", "getDashPattern",
				new Class<?>[] {},
				(g, p) -> objectSink = DisplayTools.getDashPattern());
		add(cases, "drawPoint.int", "drawPoint",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, (int) p.x, (int) p.y, (int) p.size, p.fill));
		add(cases, "drawCircle.float", "drawCircle",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, boolean.class },
				(g, p) -> DisplayTools.drawCircle(g, p.x, p.y, p.size, p.fill));
		add(cases, "drawPoint.int.Paint", "drawPoint",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, Paint.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, (int) p.x, (int) p.y, (int) p.size, p.paint, p.fill));
		add(cases, "drawPoint.double", "drawPoint",
				new Class<?>[] { Graphics2D.class, double.class, double.class, double.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, (double) p.x, (double) p.y, (double) (p.size * 0.5f), p.fill));
		add(cases, "drawPoint.double.Paint", "drawPoint",
				new Class<?>[] { Graphics2D.class, double.class, double.class, double.class, Paint.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, (double) p.x, (double) p.y, (double) (p.size * 0.5f), p.paint, p.fill));
		add(cases, "drawRectangle.shape", "drawRectangle",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class },
				(g, p) -> DisplayTools.drawRectangle(g, p.rectangle));
		add(cases, "drawRectangle.int", "drawRectangle",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, int.class },
				(g, p) -> DisplayTools.drawRectangle(g, (int) p.x, (int) p.y, (int) p.size, (int) p.size));
		add(cases, "drawRectangle.shape-paint", "drawRectangle",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class, Paint.class },
				(g, p) -> DisplayTools.drawRectangle(g, p.rectangle, p.paint));
		add(cases, "fillRectangle.shape", "fillRectangle",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class },
				(g, p) -> DisplayTools.fillRectangle(g, p.rectangle));
		add(cases, "fillRectangle.int", "fillRectangle",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, int.class },
				(g, p) -> DisplayTools.fillRectangle(g, (int) p.x, (int) p.y, (int) p.size, (int) p.size));
		add(cases, "fillRectangle.shape-paint", "fillRectangle",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class, Paint.class },
				(g, p) -> DisplayTools.fillRectangle(g, p.rectangle, p.paint));
		add(cases, "drawShape.Shape", "drawShape",
				new Class<?>[] { Graphics2D.class, Shape.class, boolean.class },
				(g, p) -> DisplayTools.drawShape(g, p.rectangle, p.fill));
		add(cases, "drawShape.stroke-paint", "drawShape",
				new Class<?>[] { Graphics2D.class, Shape.class, boolean.class, float.class, Paint.class },
				(g, p) -> DisplayTools.drawShape(g, p.rectangle, p.fill, 1.5f, p.paint));
		add(cases, "drawCross.float", "drawCross",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawCross(g, p.x, p.y, p.size));
		add(cases, "drawCross.double", "drawCross",
				new Class<?>[] { Graphics2D.class, double.class, double.class, double.class },
				(g, p) -> DisplayTools.drawCross(g, (double) p.x, (double) p.y, (double) p.size));
		add(cases, "drawLine.float", "drawLine",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawLine(g, p.x, p.y, (p.x + p.size), (p.y + p.size * 0.7f)));
		add(cases, "drawLine.int", "drawLine",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, int.class },
				(g, p) -> DisplayTools.drawLine(g, (int) p.x, (int) p.y, (int) (p.x + p.size), (int) (p.y + p.size * 0.7f)));
		add(cases, "drawLine.float.Paint", "drawLine",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, Paint.class },
				(g, p) -> DisplayTools.drawLine(g, p.x, p.y, (p.x + p.size), (p.y + p.size * 0.7f), p.paint));
		add(cases, "drawLine.float.stroke-paint", "drawLine",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, Stroke.class, Paint.class },
				(g, p) -> DisplayTools.drawLine(g, p.x, p.y, (p.x + p.size), (p.y + p.size * 0.7f), STROKE, p.paint));
		add(cases, "drawLine.Number", "drawLine",
				new Class<?>[] { Graphics2D.class, Number.class, Number.class, Number.class, Number.class },
				(g, p) -> DisplayTools.drawLine(g, p.nx, p.ny, p.nx2, p.ny2));
		add(cases, "drawLine.Number.Paint", "drawLine",
				new Class<?>[] { Graphics2D.class, Number.class, Number.class, Number.class, Number.class, float.class, Paint.class },
				(g, p) -> DisplayTools.drawLine(g, p.nx, p.ny, p.nx2, p.ny2, 1.5f, p.paint));
		add(cases, "drawLine.Number.stroke-paint", "drawLine",
				new Class<?>[] { Graphics2D.class, Number.class, Number.class, Number.class, Number.class, Stroke.class, Paint.class },
				(g, p) -> DisplayTools.drawLine(g, p.nx, p.ny, p.nx2, p.ny2, STROKE, p.paint));
		add(cases, "drawPath.double-array", "drawPath",
				new Class<?>[] { Graphics2D.class, double[].class, double[].class, boolean.class, boolean.class },
				(g, p) -> DisplayTools.drawPath(g, p.dx, p.dy, p.closed, p.fill));
		add(cases, "drawPath.int-array", "drawPath",
				new Class<?>[] { Graphics2D.class, int[].class, int[].class, boolean.class, boolean.class },
				(g, p) -> DisplayTools.drawPath(g, p.ix, p.iy, p.closed, p.fill));
		add(cases, "drawCube.paint-stroke", "drawCube",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class, double.class, double.class, Paint.class, Stroke.class, Paint.class },
				(g, p) -> DisplayTools.drawCube(g, p.rectangle, 6d, 6d, p.paint, STROKE, p.paint));
		add(cases, "drawRoundRect.paint-stroke", "drawRoundRect",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class, int.class, int.class, int.class, Paint.class, boolean.class, Stroke.class },
				(g, p) -> DisplayTools.drawRoundRect(g, (int) p.x, (int) p.y, (int) p.size, (int) p.size, (int) 6f, (int) 6f, p.paint, p.fill, STROKE));
		add(cases, "drawButton.int", "drawButton",
				new Class<?>[] { Graphics2D.class, int.class, int.class, int.class },
				(g, p) -> DisplayTools.drawButton(g, (int) p.x, (int) p.y, (int) (p.size * 0.5f)));
		add(cases, "drawRotatedString.String", "drawRotatedString",
				new Class<?>[] { Graphics2D.class, String.class, float.class, float.class, double.class },
				(g, p) -> DisplayTools.drawRotatedString(g, p.text, p.x, p.y, Math.toRadians(p.angle)));
		add(cases, "createDiamond.float", "createDiamond",
				new Class<?>[] { float.class, float.class, float.class, float.class },
				(g, p) -> objectSink = DisplayTools.createDiamond(p.x, p.y, p.size, p.size));
		add(cases, "drawArrow.float", "drawArrow",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawArrow(g, p.x, p.y, 7f, 0.4f, p.angle));
		add(cases, "drawArrow.float.with-shaft", "drawArrow",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawArrow(g, p.x, p.y, 7f, 0.4f, p.angle, p.size));
		add(cases, "drawCurvedArrow.float", "drawCurvedArrow",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, String.class },
				(g, p) -> DisplayTools.drawCurvedArrow(g, p.x, p.y, (p.x + p.size), (p.y + p.size * 0.7f), p.curve, 7f, 0.4f, p.text));
		add(cases, "drawPoint.float", "drawPoint",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, p.x, p.y, (p.size * 0.5f), p.fill));
		add(cases, "drawPoint.float.paint", "drawPoint",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, Paint.class, boolean.class },
				(g, p) -> DisplayTools.drawPoint(g, p.x, p.y, (p.size * 0.5f), p.paint, p.fill));
		add(cases, "drawLine.float.width-paint", "drawLine",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, float.class, Paint.class },
				(g, p) -> DisplayTools.drawLine(g, p.x, p.y, (p.x + p.size), (p.y + p.size * 0.7f), 1.5f, p.paint));
		add(cases, "drawPath.float-array", "drawPath",
				new Class<?>[] { Graphics2D.class, float[].class, float[].class, boolean.class, boolean.class },
				(g, p) -> DisplayTools.drawPath(g, p.fx, p.fy, p.closed, p.fill));
		add(cases, "drawPolyline.float-array", "drawPolyline",
				new Class<?>[] { Graphics2D.class, float[].class, float[].class },
				(g, p) -> DisplayTools.drawPolyline(g, p.fx, p.fy));
		add(cases, "drawRectangle.float", "drawRectangle",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawRectangle(g, p.x, p.y, p.size, p.size));
		add(cases, "fillRectangle.float", "fillRectangle",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.fillRectangle(g, p.x, p.y, p.size, p.size));
		add(cases, "drawCube.float-arcs", "drawCube",
				new Class<?>[] { Graphics2D.class, Rectangle2D.class, float.class, float.class, Paint.class, Stroke.class, Paint.class },
				(g, p) -> DisplayTools.drawCube(g, p.rectangle, 6f, 6f, p.paint, STROKE, p.paint));
		add(cases, "drawRoundRect.float", "drawRoundRect",
				new Class<?>[] { Graphics2D.class, float.class, float.class, float.class, float.class, float.class, float.class, Paint.class, boolean.class, Stroke.class },
				(g, p) -> DisplayTools.drawRoundRect(g, p.x, p.y, p.size, p.size, 6f, 6f, p.paint, p.fill, STROKE));
		add(cases, "drawRotatedString.float", "drawRotatedString",
				new Class<?>[] { Graphics2D.class, String.class, float.class, float.class, float.class },
				(g, p) -> DisplayTools.drawRotatedString(g, p.text, p.x, p.y, (float) Math.toRadians(p.angle)));
		add(cases, "hints.quality", "setRenderingHintsForMaximumQuality",
				new Class<?>[] { Graphics2D.class },
				(g, p) -> DisplayTools.setRenderingHintsForMaximumQuality(g));
		add(cases, "hints.balanced-quality", "setRenderingHintsForQuality",
				new Class<?>[] { Graphics2D.class },
				(g, p) -> DisplayTools.setRenderingHintsForQuality(g));
		add(cases, "hints.speed", "setRenderingHintsForMaximumSpeed",
				new Class<?>[] { Graphics2D.class },
				(g, p) -> DisplayTools.setRenderingHintsForMaximumSpeed(g));
		cases.add(new Case("scene.96-draw-calls", null, (g, p) -> {
			for (int i = 0; i < 16; i++) {
				float x = 12f + (i % 4) * 60f;
				float y = 12f + (i / 4) * 60f;
				g.setPaint(p.paint);
				DisplayTools.drawCircle(g, x + 10f, y + 10f, p.size * 0.3f, true);
				DisplayTools.drawLine(g, x, y, x + 40f, y + 32f);
				DisplayTools.drawRoundRect(g, (int) x, (int) y, 40, 32, 6, 6, p.paint, false, STROKE);
				DisplayTools.drawArrow(g, x + 40f, y + 24f, 7f, 0.4f, p.angle);
				DisplayTools.drawRotatedString(g, p.sceneText, x, y + 44f, 0f);
				g.translate(x + 28f, y + 10f);
				DisplayTools.drawPath(g, p.sceneX, p.sceneY, true, false);
				g.translate(-x - 28f, -y - 10f);
			}
		}));
		cases.add(new Case("image.scaled", null, (g, p) ->
				g.drawImage(SCALE_IMAGE, (int) p.x, (int) p.y, (int) (p.size * 3f),
						(int) (p.size * 2f), null)));
		return cases;
	}

	private static void add(List<Case> cases, String name, String method, Class<?>[] parameters,
			Operation operation) {
		try {
			cases.add(new Case(name, DisplayTools.class.getMethod(method, parameters), operation));
		} catch (NoSuchMethodException e) {
			throw new IllegalStateException("Benchmark API registration is outdated: " + name, e);
		}
	}

	/** Fails when a public overload has no registered benchmark case. */
	static void verifyCoverage(List<Case> cases) {
		Set<Method> covered = new HashSet<>();
		for (Case c : cases) {
			if (c.method != null) {
				covered.add(c.method);
			}
		}
		for (Method method : DisplayTools.class.getDeclaredMethods()) {
			if (Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers())
					&& !covered.contains(method)) {
				throw new IllegalStateException("Missing benchmark case: " + method);
			}
		}
	}

	private static void writeMetadata(RunOutput output, int iterations, int warmups, int batches,
			boolean allocation) throws IOException {
		Properties properties = new Properties();
		properties.setProperty("rendering.preset", System.getProperty("displayToolsBenchmark.preset", "default"));
		properties.setProperty("case.filter", System.getProperty("displayToolsBenchmark.cases", ""));
		properties.setProperty("run.timestamp.local", output.timestamp);
		properties.setProperty("run.timezone", ZoneId.systemDefault().getId());
		for (String key : List.of("java.version", "java.vm.name", "java.vm.version", "os.name", "os.version",
				"os.arch", "java.awt.headless", "java.class.path")) {
			properties.setProperty(key, System.getProperty(key, "unspecified"));
		}
		properties.setProperty("git.revision", git("rev-parse", "HEAD"));
		properties.setProperty("git.status", git("status", "--porcelain"));
		properties.setProperty("jvm.arguments", ManagementFactory.getRuntimeMXBean().getInputArguments().toString());
		properties.setProperty("processors", Integer.toString(Runtime.getRuntime().availableProcessors()));
		properties.setProperty("max.heap.bytes", Long.toString(Runtime.getRuntime().maxMemory()));
		properties.setProperty("image", "256x256 TYPE_INT_ARGB; white background; SrcOver composite");
		properties.setProperty("font", FONT.toString());
		properties.setProperty("antialiasing", "shape and text: off / on; remaining Java2D defaults");
		properties.setProperty("seed", Long.toString(SEED));
		properties.setProperty("iterations", Integer.toString(iterations));
		properties.setProperty("warmup.batches", Integer.toString(warmups));
		properties.setProperty("measurement.batches", Integer.toString(batches));
		properties.setProperty("thread.allocation.available", Boolean.toString(allocation));
		try (var writer = Files.newBufferedWriter(output.resolve("environment.properties"), StandardCharsets.UTF_8)) {
			properties.store(writer, "DisplayTools benchmark; GC counters are JVM-wide; allocation is current-thread only");
		}
	}

	private static String git(String... arguments) {
		List<String> command = new ArrayList<>(List.of("git"));
		command.addAll(Arrays.asList(arguments));
		try {
			Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
			String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
			return process.waitFor() == 0 ? output : "unavailable";
		} catch (IOException e) {
			return "unavailable";
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return "interrupted";
		}
	}

	private static void writeResults(RunOutput output, List<Result> results) throws IOException {
		List<String> rows = new ArrayList<>();
		rows.add("case,antialias,batch,iterations,elapsed_ns,ns_per_op,ops_per_second,allocated_bytes,bytes_per_op,gc_count,gc_ms");
		for (Result r : results) {
			rows.add(String.format(Locale.ROOT, "%s,%s,%d,%d,%d,%.3f,%.3f,%s,%s,%s,%s", r.name, r.antialias,
					r.batch, r.iterations, r.nanos, r.nsPerOp(), 1e9 / r.nsPerOp(), optional(r.bytes),
					r.bytes < 0 ? "NA" : String.format(Locale.ROOT, "%.3f", (double) r.bytes / r.iterations),
					optional(r.gcCount), optional(r.gcMillis)));
		}
		Files.write(output.resolve("batches.csv"), rows, StandardCharsets.UTF_8);
		rows = new ArrayList<>();
		rows.add("case,antialias,median_ns_per_op,min_ns_per_op,max_ns_per_op,stddev_ns_per_op,median_bytes_per_op");
		for (Result first : results) {
			if (first.batch != 0) {
				continue;
			}
			List<Result> group = results.stream().filter(r -> r.name.equals(first.name)
					&& r.antialias == first.antialias).toList();
			double[] times = group.stream().mapToDouble(Result::nsPerOp).sorted().toArray();
			double mean = Arrays.stream(times).average().orElseThrow();
			double deviation = Math.sqrt(Arrays.stream(times).map(v -> (v - mean) * (v - mean)).average().orElseThrow());
			double[] bytes = group.stream().filter(r -> r.bytes >= 0)
					.mapToDouble(r -> (double) r.bytes / r.iterations).sorted().toArray();
			rows.add(String.format(Locale.ROOT, "%s,%s,%.3f,%.3f,%.3f,%.3f,%s", first.name, first.antialias,
					median(times), times[0], times[times.length - 1], deviation,
					bytes.length == 0 ? "NA" : String.format(Locale.ROOT, "%.3f", median(bytes))));
		}
		Files.write(output.resolve("summary.csv"), rows, StandardCharsets.UTF_8);
	}

	private static String optional(long value) {
		return value < 0 ? "NA" : Long.toString(value);
	}

	private static double median(double[] sorted) {
		int mid = sorted.length / 2;
		return sorted.length % 2 == 0 ? (sorted[mid - 1] + sorted[mid]) * 0.5 : sorted[mid];
	}

	private static void writeGallery(RunOutput output, List<Case> cases, Input[] inputs) throws IOException {
		int columns = 4;
		int tileHeight = SIZE + 32;
		BufferedImage gallery = new BufferedImage(columns * SIZE,
				((cases.size() + columns - 1) / columns) * tileHeight, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = gallery.createGraphics();
		try {
			g.setColor(Color.WHITE);
			g.fillRect(0, 0, gallery.getWidth(), gallery.getHeight());
			for (int i = 0; i < cases.size(); i++) {
				Graphics2D tile = (Graphics2D) g.create((i % columns) * SIZE, (i / columns) * tileHeight,
						SIZE, tileHeight);
				try {
					configure(tile, true);
					tile.setColor(Color.BLACK);
					tile.drawString(cases.get(i).name, 5, 16);
					tile.translate(0, 32);
					tile.clipRect(0, 0, SIZE, SIZE);
					prepare(tile);
					for (int sample : new int[] { 3, 48, 112, 197 }) {
						cases.get(i).operation.draw(tile, inputs[sample]);
						if (cases.get(i).name.startsWith("hints.")) {
							Input input = inputs[sample];
							DisplayTools.drawCircle(tile, input.x, input.y, input.size, false);
							DisplayTools.drawLine(tile, input.x, input.y, input.x + input.size, input.y + 12f);
							tile.drawString(input.text, input.x, input.y + input.size);
						}
						if (cases.get(i).method != null
								&& Shape.class.isAssignableFrom(cases.get(i).method.getReturnType())) {
							tile.draw((Shape) objectSink);
						}
					}
				} finally {
					tile.dispose();
				}
			}
		} finally {
			g.dispose();
		}
		ImageIO.write(gallery, "png", output.resolve("gallery.png").toFile());
	}

	@FunctionalInterface
	private interface Operation {
		void draw(Graphics2D g, Input input);
	}

	private record Case(String name, Method method, Operation operation) {
	}

	private record Result(String name, boolean antialias, int batch, int iterations, long nanos,
			long bytes, long gcCount, long gcMillis) {
		double nsPerOp() {
			return (double) nanos / iterations;
		}
	}

	/** Optional HotSpot allocation counters; unsupported JVMs report NA. */
	private static final class Allocation {
		private com.sun.management.ThreadMXBean bean;
		private final long thread = Thread.currentThread().threadId();

		Allocation() {
			var candidate = ManagementFactory.getThreadMXBean();
			if (candidate instanceof com.sun.management.ThreadMXBean extended
					&& extended.isThreadAllocatedMemorySupported()) {
				try {
					if (!extended.isThreadAllocatedMemoryEnabled()) {
						extended.setThreadAllocatedMemoryEnabled(true);
					}
					bean = extended;
				} catch (SecurityException | UnsupportedOperationException e) {
					bean = null;
				}
			}
		}

		boolean available() {
			return bean != null;
		}

		long bytes() {
			return bean == null ? -1 : bean.getThreadAllocatedBytes(thread);
		}
	}

	/** Fixed input population including fractional positions, alpha and path lengths. */
	private static final class Input {
		final float x;
		final float y;
		final float size;
		final float angle;
		final float curve;
		final float[] fx;
		final float[] fy;
		final double[] dx;
		final double[] dy;
		final int[] ix;
		final int[] iy;
		final int[] sceneX;
		final int[] sceneY;
		final String sceneText;
		final Number nx;
		final Number ny;
		final Number nx2;
		final Number ny2;
		final Rectangle2D.Float rectangle;
		final Paint paint;
		final String text;
		final boolean fill;
		final boolean closed;

		Input(Random random, int index) {
			x = 25f + random.nextFloat() * 150f;
			y = 25f + random.nextFloat() * 150f;
			size = 2f + random.nextFloat() * 40f;
			angle = random.nextFloat() * 360f;
			curve = random.nextFloat() - 0.5f;
			fill = (index & 1) == 0;
			closed = (index & 2) == 0;
			paint = new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256),
					(index & 4) == 0 ? 255 : 96);
			rectangle = new Rectangle2D.Float(x, y, size, size * 0.7f);
			text = index % 2 == 0 ? "Pose 123" : "Label \u00e4\u00f6\u00fc \u20ac";
			nx = Double.valueOf(x);
			ny = Double.valueOf(y);
			nx2 = Double.valueOf(x + size);
			ny2 = Double.valueOf(y + size * 0.7f);
			int count = new int[] { 3, 16, 128 }[index % 3];
			fx = new float[count];
			fy = new float[count];
			dx = new double[count];
			dy = new double[count];
			ix = new int[count];
			iy = new int[count];
			sceneX = new int[count];
			sceneY = new int[count];
			sceneText = "L" + index;
			for (int i = 0; i < count; i++) {
				float a = i * 6.2831855f / count;
				fx[i] = x + (float) Math.cos(a) * size;
				fy[i] = y + (float) Math.sin(a) * size;
				dx[i] = fx[i];
				dy[i] = fy[i];
				ix[i] = Math.round(fx[i]);
				iy[i] = Math.round(fy[i]);
				sceneX[i] = Math.round((float) Math.cos(a) * 5f);
				sceneY[i] = Math.round((float) Math.sin(a) * 5f);
			}
		}
	}
}
