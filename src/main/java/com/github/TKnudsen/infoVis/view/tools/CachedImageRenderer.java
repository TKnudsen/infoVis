package com.github.TKnudsen.infoVis.view.tools;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

import javax.imageio.ImageIO;

/**
 * Renders images in the background and caches them by an arbitrary key, e.g.
 * the pixel size of a size-dependent visual. Rendering is expensive by
 * assumption: it never runs on the calling thread, a stale or missing image
 * returns {@code null} (or the last good image, if only stale) while a render
 * is queued, and the queued render runs at most once per key at a time.
 *
 * <p>
 * Rendering serializes behind one background thread by default, since this is
 * meant for render functions that are not safe to call concurrently (e.g.
 * off-screen 3D canvases) as much as for ones that merely benefit from not
 * competing with each other. Pass a different {@link ExecutorService} to the
 * constructor to relax this for a render function that is safe under
 * concurrency.
 * </p>
 *
 * <p>
 * An optional disk cache keyed by a caller-supplied description of the key
 * (hashed internally) avoids re-rendering across runs. Enable it with
 * {@link #setDiskCache(File, Function)}.
 * </p>
 *
 * @param <K> the cache key, e.g. a pixel size or a (size, variant) record
 * @version 1.0
 * @since 2026
 */
public class CachedImageRenderer<K> {

	/**
	 * Renders the image for one key. Called on the renderer's executor, never on
	 * the calling thread.
	 *
	 * @param <K> the cache key
	 */
	public interface ImageRenderFunction<K> {
		BufferedImage render(K key);
	}

	private static final ExecutorService DEFAULT_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "cached-image-render");
		thread.setDaemon(true);
		return thread;
	});

	private final ImageRenderFunction<K> renderFunction;
	private final ExecutorService executor;

	private final Map<K, BufferedImage> imagesByKey = new ConcurrentHashMap<>();
	private final Set<K> pendingKeys = ConcurrentHashMap.newKeySet();
	private final Set<K> failedKeys = ConcurrentHashMap.newKeySet();
	private final Set<K> staleKeys = ConcurrentHashMap.newKeySet();

	private File cacheDirectory;
	private Function<K, String> diskCacheDescription;

	private volatile Runnable onImageReady = () -> {
	};

	/**
	 * @param renderFunction renders the image for a key; runs on the default
	 *                       single-threaded executor, shared across every instance
	 *                       created with this constructor
	 */
	public CachedImageRenderer(ImageRenderFunction<K> renderFunction) {
		this(renderFunction, DEFAULT_EXECUTOR);
	}

	/**
	 * @param renderFunction renders the image for a key
	 * @param executor       executor the renders are submitted to
	 */
	public CachedImageRenderer(ImageRenderFunction<K> renderFunction, ExecutorService executor) {
		this.renderFunction = renderFunction;
		this.executor = executor;
	}

	/**
	 * @param onImageReady called (not necessarily on the calling or the render
	 *                     thread) after a render finishes, successfully or not
	 */
	public void setOnImageReady(Runnable onImageReady) {
		this.onImageReady = onImageReady == null ? () -> {
		} : onImageReady;
	}

	/**
	 * Enables a disk cache alongside the in-memory one. The description is hashed
	 * into the cache file name, so it should capture everything the rendered image
	 * depends on (not just the key, if the render function also reads other mutable
	 * state).
	 *
	 * @param cacheDirectory       directory for cached PNG files; null disables
	 *                             disk caching
	 * @param diskCacheDescription describes everything a key's rendered image
	 *                             depends on; null disables disk caching
	 */
	public void setDiskCache(File cacheDirectory, Function<K, String> diskCacheDescription) {
		this.cacheDirectory = cacheDirectory;
		this.diskCacheDescription = diskCacheDescription;
	}

	/**
	 * Returns the cached image for the key, or null if it is not yet rendered.
	 * While a cached image is stale (see {@link #invalidate(Object)}), it is still
	 * returned here, and a fresh render is queued to replace it.
	 *
	 * @param key the cache key
	 * @return the cached image, possibly stale, or null
	 */
	public BufferedImage get(K key) {
		BufferedImage cached = imagesByKey.get(key);
		if (cached != null && !staleKeys.contains(key))
			return cached;
		if (!failedKeys.contains(key) && pendingKeys.add(key))
			executor.submit(() -> renderInBackground(key));
		return cached;
	}

	/**
	 * Marks the key's cached image stale: it is still returned by {@link #get}, but
	 * a fresh render is queued to replace it, and a render that previously failed
	 * is retried.
	 */
	public void invalidate(K key) {
		staleKeys.add(key);
		failedKeys.remove(key);
	}

	/**
	 * Marks every currently cached key stale (see {@link #invalidate(Object)}).
	 * Called when something that every rendered image depends on changes, e.g. a
	 * color or input shared across keys.
	 */
	public void invalidateAll() {
		staleKeys.addAll(imagesByKey.keySet());
		failedKeys.clear();
	}

	private void renderInBackground(K key) {
		try {
			staleKeys.remove(key);
			File file = fileFor(key);
			BufferedImage image = file != null && file.exists() ? ImageIO.read(file) : null;
			if (image == null) {
				image = renderFunction.render(key);
				if (file != null)
					saveImage(image, file);
			}
			imagesByKey.put(key, image);
		} catch (Throwable e) {
			// Throwable, not RuntimeException: an Error from the render function (e.g. a
			// missing JVM module-access argument for a native renderer) must not vanish
			// silently on the background thread
			failedKeys.add(key);
			e.printStackTrace();
		} finally {
			pendingKeys.remove(key);
			onImageReady.run();
		}
	}

	private File fileFor(K key) {
		if (cacheDirectory == null || diskCacheDescription == null)
			return null;
		return new File(cacheDirectory, "image-" + hash(diskCacheDescription.apply(key)) + ".png");
	}

	private static String hash(String description) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(description.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (int i = 0; i < 16; i++)
				hex.append(String.format("%02x", hash[i]));
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void saveImage(BufferedImage image, File file) {
		try {
			file.getParentFile().mkdirs();
			ImageIO.write(image, "png", file);
		} catch (IOException e) {
			System.err.println("CachedImageRenderer: could not store image " + file + ": " + e.getMessage());
		}
	}
}
