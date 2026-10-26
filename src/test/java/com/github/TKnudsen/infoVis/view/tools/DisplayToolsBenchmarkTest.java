package com.github.TKnudsen.infoVis.view.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Verifies benchmark execution, report structure and untimed rendering output.
 * Timing thresholds are deliberately excluded from automated correctness tests.
 *
 * @version 1.0
 * @since 2026-10-16
 */
public class DisplayToolsBenchmarkTest {

	@Rule
	public final TemporaryFolder temporary = new TemporaryFolder();

	/**
	 * Executes all registered overloads in both rendering modes and verifies that
	 * the reports contain usable measurements and a nonempty rendered gallery.
	 *
	 * @throws Exception if execution or report reading fails
	 */
	@Test
	public void producesCompleteReports() throws Exception {
		Path output = temporary.newFolder().toPath();
		output = DisplayToolsBenchmark.run(output, 16, 1, 2);
		String timestamp = output.getFileName().toString();
		assertTrue(timestamp.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}-\\d{2}-\\d{2}-\\d{3}"));
		try (var files = Files.list(output)) {
			List<Path> reports = files.toList();
			assertEquals(5, reports.size());
			for (Path report : reports) {
				assertTrue(report.getFileName().toString().startsWith(timestamp + " "));
			}
		}
		List<String> summary = Files.readAllLines(output.resolve(timestamp + " summary.csv"), StandardCharsets.UTF_8);
		List<String> batches = Files.readAllLines(output.resolve(timestamp + " batches.csv"), StandardCharsets.UTF_8);
		assertTrue(summary.size() >= 73);
		assertEquals(1 + (summary.size() - 1) * 2, batches.size());
		for (String row : batches.subList(1, batches.size())) {
			String[] values = row.split(",");
			assertEquals(11, values.length);
			assertTrue(Double.parseDouble(values[5]) > 0);
			assertTrue(values[8].equals("NA") || Double.parseDouble(values[8]) >= 0);
		}
		assertTrue(Files.readString(output.resolve(timestamp + " environment.properties")).contains("git.revision="));
		BufferedImage gallery = ImageIO.read(output.resolve(timestamp + " gallery.png").toFile());
		assertEquals(1024, gallery.getWidth());
		boolean painted = false;
		for (int y = 0; y < gallery.getHeight(); y += 3) {
			for (int x = 0; x < gallery.getWidth(); x += 3) {
				if ((y % 288) >= 32 && gallery.getRGB(x, y) != 0xffffffff) {
					painted = true;
				}
			}
		}
		assertTrue("Gallery must contain drawing output below its captions", painted);
		assertNotEquals(0, Files.size(output.resolve(timestamp + " summary.csv")));
	}

	/**
	 * Starts sharing a millisecond must preserve all earlier run contents.
	 *
	 * @throws Exception if directory reservation or file access fails
	 */
	@Test
	public void preservesRunsWithIdenticalTimestamps() throws Exception {
		Path root = temporary.newFolder().toPath();
		String timestamp = "2026-10-16 14-12-34-001";
		Path first = DisplayToolsBenchmark.createRunDirectory(root, timestamp);
		Path marker = first.resolve(timestamp + " summary.csv");
		Files.writeString(marker, "preserved");
		Path second = DisplayToolsBenchmark.createRunDirectory(root, timestamp);
		assertNotEquals(first, second);
		assertEquals(timestamp + "-1", second.getFileName().toString());
		assertEquals("preserved", Files.readString(marker));
	}

	/** Rejects invalid run sizes before creating results. */
	@Test(expected = IllegalArgumentException.class)
	public void rejectsEmptyRuns() throws Exception {
		DisplayToolsBenchmark.run(temporary.getRoot().toPath(), 0, 1, 1);
	}
}
