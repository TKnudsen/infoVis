package com.github.TKnudsen.infoVis.view.panels.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

/**
 * <p>
 * Exercises the real WebKit engine against local HTTP pages: JavaScript,
 * replacement navigation, history, validation, visible failures and disposal.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class WebBrowserPanelTest {
	@Test
	public void realEngineLoadsJavaScriptAndNavigatesWithoutAFullBrowser() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			String title = exchange.getRequestURI().getPath().contains("second") ? "Second" : "First";
			byte[] body = ("<html><head><title>Initial</title></head><body>" + title
					+ "<script>document.title='" + title + " via JS';</script></body></html>")
					.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		WebBrowserPanel[] browser = {null};
		SwingUtilities.invokeAndWait(() -> {
			WebBrowserPanel closing = new WebBrowserPanel();
			closing.loadURL("http://127.0.0.1:" + server.getAddress().getPort() + "/pending");
			closing.close();
			closing.close();
			assertEquals("CLOSED", closing.getLoadState());
			browser[0] = new WebBrowserPanel();
		});
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		try {
			browser[0].loadURL(base + "/first");
			await(() -> browser[0].getPageTitle().equals("First via JS"));
			browser[0].loadURL(base + "/second");
			await(() -> browser[0].getPageTitle().equals("Second via JS"));
			browser[0].goBack();
			await(() -> browser[0].getPageTitle().equals("First via JS"));
			browser[0].goForward();
			await(() -> browser[0].getPageTitle().equals("Second via JS"));
			// Rapid replacement must eventually display the last requested page.
			for (int i = 0; i < 6; i++) {
				browser[0].loadURL(base + "/first");
				browser[0].loadURL(base + "/second");
			}
			await(() -> browser[0].getCurrentURL().endsWith("/second")
					&& browser[0].getPageTitle().equals("Second via JS")
					&& browser[0].getLoadState().equals("SUCCEEDED"));
			browser[0].loadURL(null);
			await(() -> browser[0].getCurrentURL().isBlank() && browser[0].getPageTitle().isBlank());
			browser[0].loadURL(base + "/second");
			await(() -> browser[0].getPageTitle().equals("Second via JS"));
			try {
				browser[0].loadURL("file:///C:/private.txt");
				fail("Local files must not be accepted as website URLs");
			} catch (IllegalArgumentException expected) {
				assertTrue(browser[0].getCurrentURL().startsWith(base));
			}
			server.stop(0);
			browser[0].loadURL(base + "/unavailable");
			await(() -> browser[0].getLoadState().equals("FAILED"));
			assertFalse(browser[0].getLastError().isBlank());
		} finally {
			server.stop(0);
			browser[0].close();
		}
		browser[0].loadURL(base + "/after-close");
		assertEquals("CLOSED", browser[0].getLoadState());
	}

	private static void await(BooleanSupplier condition) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
		while (!condition.getAsBoolean() && System.nanoTime() < deadline)
			Thread.sleep(40);
		assertTrue("Browser condition did not complete", condition.getAsBoolean());
	}
}
