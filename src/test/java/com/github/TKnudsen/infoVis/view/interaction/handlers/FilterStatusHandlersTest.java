package com.github.TKnudsen.infoVis.view.interaction.handlers;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * <p>
 * Verifies filter snapshot round trips and immediate reporting of load failures.
 * </p>
 *
 * @version 1.00
 * @since 2026-12-06
 */
public class FilterStatusHandlersTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void restoresSnapshotAndKeepsUnknownIdentifiersIncluded() {
		Path file = temporaryFolder.getRoot().toPath().resolve("status.json");
		List<String> items = List.of("included", "excluded");
		FilterStatusHandlers.saveFilterStatus(items, value -> value,
				value -> value.equals("included"), file.toString());
		Predicate<String> restored = FilterStatusHandlers.loadFilterStatus(items, value -> value, file.toString());
		assertTrue(restored.test("included"));
		assertFalse(restored.test("excluded"));
		assertTrue(restored.test("new item"));
	}

	@Test
	public void missingFileFailsDuringLoadWithPathAndCause() {
		assertLoadFailure(temporaryFolder.getRoot().toPath().resolve("absent.json"));
	}

	@Test
	public void malformedFileFailsDuringLoadWithPathAndCause() throws Exception {
		Path file = temporaryFolder.newFile("malformed.json").toPath();
		Files.writeString(file, "{ invalid JSON");
		assertLoadFailure(file);
	}

	@Test
	public void nullSnapshotFailsDuringLoadWithPathAndCause() throws Exception {
		Path file = temporaryFolder.newFile("null.json").toPath();
		Files.writeString(file, "null");
		assertLoadFailure(file);
	}

	private void assertLoadFailure(Path file) {
		try {
			FilterStatusHandlers.loadFilterStatus(List.of("item"), value -> value, file.toString());
			fail("Loading must fail before returning a predicate");
		} catch (UncheckedIOException exception) {
			assertTrue(exception.getMessage().contains(file.toString()));
			assertNotNull(exception.getCause());
		}
	}
}
