package com.github.TKnudsen.infoVis.view.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.util.Arrays;

import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableColumn;

import org.junit.Test;

/**
 * <p>
 * Verifies column-model rebinding, caption ordering and listener disposal.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class VerticalTableHeaderLabelsTest {

	@Test
	public void captionsFollowResizeReorderAndReplacementWithoutLeakingListeners() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JTable table = new JTable(new Object[][]{{1, 2}}, new Object[]{"Alpha", "Beta"});
			VerticalTableHeaderLabels labels = new VerticalTableHeaderLabels(table, c -> true);
			JPanel parent = new JPanel();
			parent.add(labels);
			parent.addNotify();
			DefaultTableColumnModel old = (DefaultTableColumnModel) table.getColumnModel();
			try {
				assertTrue(Arrays.asList(old.getColumnModelListeners()).contains(labels));
				old.getColumn(0).setWidth(110);
				old.moveColumn(0, 1);
				assertEquals("Beta", labels.getToolTipText(event(labels, 5)));
				assertEquals(old.getTotalColumnWidth(), labels.getPreferredSize().width);
				DefaultTableColumnModel replacement = new DefaultTableColumnModel();
				TableColumn column = new TableColumn(0, 95);
				column.setHeaderValue("Replacement");
				replacement.addColumn(column);
				table.setColumnModel(replacement);
				assertFalse(Arrays.asList(old.getColumnModelListeners()).contains(labels));
				assertTrue(Arrays.asList(replacement.getColumnModelListeners()).contains(labels));
				assertEquals(95, labels.getPreferredSize().width);
				assertEquals("Replacement", labels.getToolTipText(event(labels, 5)));
				parent.removeNotify();
				assertFalse(Arrays.asList(replacement.getColumnModelListeners()).contains(labels));
			} finally {
				if (parent.isDisplayable())
					parent.removeNotify();
			}
		});
	}

	private static MouseEvent event(Component component, int x) {
		return new MouseEvent(component, MouseEvent.MOUSE_MOVED, 0, 0, x, 10, x, 10, 0, false, MouseEvent.NOBUTTON);
	}

}
