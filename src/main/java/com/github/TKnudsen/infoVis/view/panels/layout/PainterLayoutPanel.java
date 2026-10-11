package com.github.TKnudsen.infoVis.view.panels.layout;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.github.TKnudsen.infoVis.view.painters.ChartPainter;

import de.javagl.layoutanalyzer.Layout;
import de.javagl.layoutanalyzer.objects.LayoutObject;
import de.javagl.layoutanalyzer.ui.LayoutPanel;

/**
 * Base panel for displaying a {@code de.javagl.layoutanalyzer} {@link Layout}
 * whose objects are {@link PainterLayoutObject}s: paints each object's
 * {@link ChartPainter} and keeps an id-to-object lookup (the layout engine
 * itself has no concept of stable object identity beyond {@link
 * LayoutObject} reference equality).
 *
 * @version 1.0
 * @since 2026
 */
public class PainterLayoutPanel extends LayoutPanel<LayoutObject> {

	private static final long serialVersionUID = 1L;

	private final Map<Long, PainterLayoutObject> painterLayoutObjects = new HashMap<>();

	public PainterLayoutPanel(Layout<LayoutObject> layout) {
		super(layout);
		setBackground(null);
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);
		paintPainters((Graphics2D) g);
	}

	/**
	 * Paints every node's {@link ChartPainter}, without the background clear
	 * {@link #paintComponent(Graphics)} does first -- exposed so a subclass
	 * (e.g. {@code NodeLinkDiagram}, which needs to draw edges UNDERNEATH node
	 * painters, not through the combined {@code super.paintComponent}) can
	 * call just this part. Calling {@code super.paintComponent(g2)} for that
	 * purpose instead would silently erase anything already drawn first: the
	 * inherited {@code LayoutPanel.paintComponent} does its own background
	 * clear as part of painting, which wipes out edges (or anything else)
	 * drawn before it in the same frame.
	 */
	protected void paintPainters(Graphics2D g2) {
		for (LayoutObject layoutObject : getLayoutObjects())
			if (layoutObject instanceof PainterLayoutObject painterLayoutObject) {
				ChartPainter painter = painterLayoutObject.getPainter();
				if (painter != null)
					painter.draw(g2);
			}
	}

	public void addLayoutObject(Long id, PainterLayoutObject painterLayoutObject) {
		if (painterLayoutObject == null)
			throw new IllegalArgumentException("painterLayoutObject must not be null");

		super.addLayoutObject(painterLayoutObject);
		painterLayoutObjects.put(id, painterLayoutObject);
	}

	public PainterLayoutObject getLayoutObject(Long id) {
		return painterLayoutObjects.get(id);
	}

	public Set<Long> getIDs() {
		return painterLayoutObjects.keySet();
	}

	public boolean removeLayoutObject(Long id) {
		PainterLayoutObject layoutObject = painterLayoutObjects.remove(id);
		if (layoutObject == null)
			return false;

		super.removeLayoutObject(layoutObject);
		return true;
	}

	public boolean removeLayoutObject(LayoutObject layoutObject) {
		super.removeLayoutObject(layoutObject);

		List<Long> idsToRemove = new ArrayList<>();
		for (Map.Entry<Long, PainterLayoutObject> entry : painterLayoutObjects.entrySet())
			if (entry.getValue().equals(layoutObject))
				idsToRemove.add(entry.getKey());

		for (Long id : idsToRemove)
			painterLayoutObjects.remove(id);

		return !idsToRemove.isEmpty();
	}

	public void clearLayoutObjects() {
		painterLayoutObjects.clear();
	}

	public int getLayoutObjectCount() {
		return painterLayoutObjects.size();
	}

	public boolean hasLayoutObject(Long id) {
		return painterLayoutObjects.containsKey(id);
	}
}
