package com.github.TKnudsen.infoVis.view.interaction.handlers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Function;
import java.util.function.Predicate;

import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataObject;
import com.github.TKnudsen.ComplexDataObject.model.io.json.JSONLoader;
import com.github.TKnudsen.ComplexDataObject.model.io.json.JSONWriter;
import com.github.TKnudsen.ComplexDataObject.model.io.parsers.objects.BooleanParser;

/**
 * <p>
 * Static helpers for filtering collections by predicate, and for
 * loading/saving per-element filter status to/from JSON.
 * </p>
 *
 * @version 1.01
 */
public class FilterStatusHandlers {

	public static <T> FilterStatusHandler<T> create() {
		return new FilterStatusHandler<T>();
	}

	/**
	 * returns a new collection of elements which are true according to the
	 * predicate. Other elements are filtered out.
	 * 
	 * @param <T>          t
	 * @param elements     elements
	 * @param filterStatus filter
	 * @return collection
	 */
	public static <T> Collection<T> filter(Collection<T> elements, Predicate<T> filterStatus) {
		Collection<T> returnElements = new ArrayList<>();

		if (elements != null)
			for (T t : elements)
				if (filterStatus.test(t))
					returnElements.add(t);

		return returnElements;
	}

	/**
	 * Loads a saved status snapshot. Identifiers absent from the snapshot remain
	 * included. Loading errors are reported before a predicate is returned.
	 *
	 * @param <T>        t
	 * @param elements   elements
	 * @param identifyer identifier
	 * @param fileName   file
	 * @return predicate
	 * @throws UncheckedIOException if the snapshot cannot be read or contains no object
	 */
	public static <T> Predicate<T> loadFilterStatus(Collection<T> elements, Function<T, String> identifyer,
			String fileName) {
		BooleanParser booleanParser = new BooleanParser();

		ComplexDataObject cdo;
		try {
			cdo = JSONLoader.loadFromFile(fileName, false);
			if (cdo == null)
				throw new IOException("Filter status snapshot contains no object");
		} catch (IOException e) {
			throw new UncheckedIOException("Could not load filter status from " + fileName, e);
		}

		return t -> {
			Object b = cdo.getAttribute(identifyer.apply(t));
			return (b == null) ? true : booleanParser.apply(b);
		};
	}

	/**
	 * @param <T>          t
	 * @param elements     elements
	 * @param identifyer   identifier
	 * @param filterStatus filter status
	 * @param fileName     name
	 */
	public static <T> void saveFilterStatus(Collection<T> elements, Function<T, String> identifyer,
			Predicate<T> filterStatus, String fileName) {
		ComplexDataObject cdo = new ComplexDataObject();
		for (T t : elements) {
			boolean test = filterStatus.test(t);
			cdo.add(identifyer.apply(t), test);
		}

		JSONWriter.writeToFile(cdo, fileName);
	}

	private FilterStatusHandlers() {

	}
}
