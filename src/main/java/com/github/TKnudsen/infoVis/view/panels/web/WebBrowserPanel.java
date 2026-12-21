package com.github.TKnudsen.infoVis.view.panels.web;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.net.URI;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

/**
 * <p>
 * Minimal Swing-embedded web browser with navigation, reload and external
 * opening. Construct on the Swing EDT. Navigation and close may be called from
 * any thread; JavaFX objects remain confined to the FX thread. Close releases
 * this panel's page without shutting down the shared JavaFX runtime. Only
 * HTTP(S) URLs are accepted; a null or blank URL clears the current page. No
 * Java object bridge is exposed to website JavaScript.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class WebBrowserPanel extends JPanel implements AutoCloseable {
	private static final long serialVersionUID = 1L;
	private final JFXPanel content;
	private final JTextField address = new JTextField();
	private final JLabel status = new JLabel("Browser wird vorbereitet…");
	private final JButton back = new JButton("←"), forward = new JButton("→"), reload = new JButton("Neu laden"),
			external = new JButton("Extern öffnen");
	private WebEngine engine;
	private volatile String location = "", pageTitle = "", loadState = "READY", lastError = "";
	private volatile boolean closed;
	private String requested = "";

	/**
	 * Creates the browser toolbar and embedded view on the Swing EDT.
	 *
	 * @throws IllegalStateException
	 *             if called outside the Swing EDT
	 */
	public WebBrowserPanel() {
		super(new BorderLayout(4, 4));
		if (!SwingUtilities.isEventDispatchThread())
			throw new IllegalStateException("Construct WebBrowserPanel on the Swing EDT");
		setName("webBrowserPanel");
		JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 3, 0));
		buttons.add(back);
		buttons.add(forward);
		buttons.add(reload);
		buttons.add(external);
		JPanel toolbar = new JPanel(new BorderLayout(4, 3));
		toolbar.add(buttons, BorderLayout.NORTH);
		toolbar.add(address, BorderLayout.CENTER);
		add(toolbar, BorderLayout.NORTH);
		add(status, BorderLayout.SOUTH);
		back.setEnabled(false);
		forward.setEnabled(false);
		reload.setEnabled(false);
		external.setEnabled(false);
		back.addActionListener(event -> goBack());
		forward.addActionListener(event -> goForward());
		reload.addActionListener(event -> reload());
		external.addActionListener(event -> openExternal());
		address.addActionListener(event -> {
			try {
				loadURL(address.getText());
			} catch (IllegalArgumentException invalid) {
				status.setText(invalid.getMessage());
			}
		});
		content = new JFXPanel();
		add(content, BorderLayout.CENTER);
		setPreferredSize(new Dimension(700, 600));
		setMinimumSize(new Dimension(260, 100));
		Platform.setImplicitExit(false);
		Platform.runLater(() -> {
			if (closed)
				return;
			try {
				WebView view = new WebView();
				engine = view.getEngine();
				engine.setCreatePopupHandler(features -> engine);
				engine.titleProperty()
						.addListener((observable, oldValue, newValue) -> pageTitle = newValue == null ? "" : newValue);
				engine.locationProperty().addListener((observable, oldValue, newValue) -> {
					location = newValue == null ? "" : newValue;
					SwingUtilities.invokeLater(() -> {
						if (!closed)
							address.setText(location);
					});
				});
				engine.getLoadWorker().stateProperty()
						.addListener((observable, oldValue, newValue) -> updateState(newValue));
				engine.getHistory().currentIndexProperty()
						.addListener((observable, oldValue, newValue) -> updateNavigation());
				content.setScene(new Scene(view));
				SwingUtilities.invokeLater(() -> {
					if (!closed)
						status.setText("Keine Website gewählt.");
				});
			} catch (RuntimeException | LinkageError failure) {
				lastError = failure.toString();
				loadState = "FAILED";
				SwingUtilities.invokeLater(() -> status.setText("Browser nicht verfügbar: " + lastError));
			}
		});
	}

	/**
	 * @param url
	 *            HTTP(S) website, or null/blank to cancel and clear the page
	 * @throws IllegalArgumentException
	 *             if the URL is not an absolute HTTP(S) URL
	 */
	public void loadURL(String url) {
		String target = url == null ? "" : url.strip();
		if (!target.isEmpty()) {
			URI uri = URI.create(target);
			if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
					|| uri.getHost() == null)
				throw new IllegalArgumentException("Absolute HTTP- oder HTTPS-URL erforderlich.");
		}
		SwingUtilities.invokeLater(() -> {
			if (closed)
				return;
			requested = target;
			location = "";
			pageTitle = "";
			address.setText(target);
			external.setEnabled(!target.isEmpty());
			Platform.runLater(() -> {
				if (!closed && engine != null) {
					lastError = "";
					engine.getLoadWorker().cancel();
					engine.load(target.isEmpty() ? null : target);
				}
			});
		});
	}

	/**
	 * Moves back within this browser's history, when available.
	 */
	public void goBack() {
		navigate(-1);
	}

	/**
	 * Moves forward within this browser's history, when available.
	 */
	public void goForward() {
		navigate(1);
	}

	private void navigate(int offset) {
		Platform.runLater(() -> {
			if (!closed && engine != null) {
				int next = engine.getHistory().getCurrentIndex() + offset;
				if (next >= 0 && next < engine.getHistory().getEntries().size())
					engine.getHistory().go(offset);
			}
		});
	}

	/**
	 * Reloads the current website without changing the selected application item.
	 */
	public void reload() {
		Platform.runLater(() -> {
			if (!closed && engine != null)
				engine.reload();
		});
	}

	private void updateState(Worker.State state) {
		if (closed)
			return;
		loadState = state.name();
		if (state == Worker.State.FAILED)
			lastError = String.valueOf(engine.getLoadWorker().getException());
		String message = switch (state) {
			case SCHEDULED, RUNNING -> "Website wird geladen…";
			case SUCCEEDED -> "Geladen";
			case FAILED -> "Laden fehlgeschlagen: " + lastError;
			case CANCELLED -> "Laden gestoppt";
			default -> "Browser bereit";
		};
		SwingUtilities.invokeLater(() -> {
			if (!closed) {
				status.setText(requested.isEmpty() ? "Keine Website gewählt." : message);
				status.setToolTipText(lastError.isEmpty() ? null : lastError);
			}
		});
		updateNavigation();
	}

	private void updateNavigation() {
		if (closed || engine == null)
			return;
		int index = engine.getHistory().getCurrentIndex(), count = engine.getHistory().getEntries().size();
		boolean hasPage = !engine.getLocation().isBlank();
		SwingUtilities.invokeLater(() -> {
			if (!closed) {
				back.setEnabled(index > 0);
				forward.setEnabled(index + 1 < count);
				reload.setEnabled(hasPage);
			}
		});
	}

	private void openExternal() {
		String target = location.isBlank() ? requested : location;
		if (target.isBlank())
			return;
		new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				Desktop.getDesktop().browse(URI.create(target));
				return null;
			}
			@Override
			protected void done() {
				try {
					get();
				} catch (Exception failure) {
					status.setText("Externes Öffnen fehlgeschlagen: " + failure.getMessage());
				}
			}
		}.execute();
	}

	/**
	 * @return latest browser location; safe to read outside the FX thread
	 */
	public String getCurrentURL() {
		return location;
	}

	/**
	 * @return latest website title; safe to read outside the FX thread
	 */
	public String getPageTitle() {
		return pageTitle;
	}

	/**
	 * @return latest JavaFX load-worker state name
	 */
	public String getLoadState() {
		return loadState;
	}

	/**
	 * @return latest loading error, or empty when no error was reported
	 */
	public String getLastError() {
		return lastError;
	}

	/**
	 * Cancels loading and releases the page. Does not stop other JavaFX views.
	 */
	@Override
	public void close() {
		closed = true;
		loadState = "CLOSED";
		Platform.runLater(() -> {
			if (engine != null) {
				engine.getLoadWorker().cancel();
				engine.load(null);
				engine = null;
			}
			content.setScene(null);
		});
	}
}
