package com.github.TKnudsen.infoVis.view.table;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.Objects;
import java.util.function.Predicate;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.TableColumnModelEvent;
import javax.swing.event.TableColumnModelListener;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;

/**
 * <p>
 * Additional vertical column captions above a table's normal header. Uses the
 * same column model for widths, order and tooltips, and belongs inside the
 * scroll pane's column-header viewport so captions scroll with the table.
 * Sorting and resizing remain available in the normal header below it.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class VerticalTableHeaderLabels extends JComponent implements TableColumnModelListener {

	private static final long serialVersionUID = 1L;
	private final JTable table;
	private final Predicate<TableColumn> visibleColumn;
	private TableColumnModel observedColumns;
	private final PropertyChangeListener columnModelListener = event -> observeColumnModel();
	private static final int LABEL_HEIGHT = 160;

	/**
	 * @param table
	 *            table whose column order and widths determine the captions
	 * @param visibleColumn
	 *            selects the columns receiving vertical captions
	 */
	public VerticalTableHeaderLabels(JTable table, Predicate<TableColumn> visibleColumn) {
		this.table = Objects.requireNonNull(table);
		this.visibleColumn = Objects.requireNonNull(visibleColumn);
		setToolTipText("");
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(table.getColumnModel().getTotalColumnWidth(), LABEL_HEIGHT);
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);
		var header = table.getTableHeader();
		graphics.setColor(header.getBackground());
		graphics.fillRect(0, 0, getWidth(), getHeight());
		for (int index = 0; index < table.getColumnCount(); index++) {
			TableColumn column = table.getColumnModel().getColumn(index);
			if (!visibleColumn.test(column))
				continue;
			Rectangle bounds = header.getHeaderRect(index);
			Graphics2D rotated = (Graphics2D) graphics.create();
			try {
				rotated.clipRect(bounds.x, 0, bounds.width, getHeight());
				rotated.setFont(header.getFont());
				rotated.setColor(header.getForeground());
				var metrics = rotated.getFontMetrics();
				String name = String.valueOf(column.getHeaderValue());
				String text = name;
				while (!text.isEmpty() && metrics.stringWidth(text) > getHeight() - 12)
					text = text.substring(0, text.length() - 1);
				rotated.translate(bounds.x + (bounds.width + metrics.getAscent() - metrics.getDescent()) / 2.0,
						getHeight() - 6);
				rotated.rotate(-Math.PI / 2);
				rotated.drawString(text, 0, 0);
			} finally {
				rotated.dispose();
			}
		}
	}

	@Override
	public String getToolTipText(MouseEvent event) {
		int index = table.getColumnModel().getColumnIndexAtX(event.getX());
		if (index < 0)
			return null;
		TableColumn column = table.getColumnModel().getColumn(index);
		return visibleColumn.test(column) ? String.valueOf(column.getHeaderValue()) : null;
	}

	@Override
	public void addNotify() {
		super.addNotify();
		table.addPropertyChangeListener("columnModel", columnModelListener);
		observeColumnModel();
	}

	@Override
	public void removeNotify() {
		table.removePropertyChangeListener("columnModel", columnModelListener);
		if (observedColumns != null) {
			observedColumns.removeColumnModelListener(this);
			observedColumns = null;
		}
		super.removeNotify();
	}

	private void observeColumnModel() {
		if (observedColumns != null)
			observedColumns.removeColumnModelListener(this);
		observedColumns = table.getColumnModel();
		observedColumns.addColumnModelListener(this);
		revalidate();
		repaint();
	}

	@Override
	public void columnAdded(TableColumnModelEvent event) {
		revalidate();
		repaint();
	}

	@Override
	public void columnRemoved(TableColumnModelEvent event) {
		revalidate();
		repaint();
	}

	@Override
	public void columnMoved(TableColumnModelEvent event) {
		repaint();
	}

	@Override
	public void columnMarginChanged(ChangeEvent event) {
		revalidate();
		repaint();
	}

	@Override
	public void columnSelectionChanged(ListSelectionEvent event) {
	}
}
