package com.github.TKnudsen.infoVis.view.painters.barchart;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RectangularShape;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import com.github.TKnudsen.ComplexDataObject.model.tools.DataConversion;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;
import com.github.TKnudsen.infoVis.view.interaction.IClickSelection;
import com.github.TKnudsen.infoVis.view.interaction.IRectangleSelection;
import com.github.TKnudsen.infoVis.view.interaction.ISelectionVisualizer;
import com.github.TKnudsen.infoVis.view.interaction.ITooltip;
import com.github.TKnudsen.infoVis.view.painters.ChartPainter;
import com.github.TKnudsen.infoVis.view.painters.barchart.bar.BarPainter;
import com.github.TKnudsen.infoVis.view.tools.DisplayTools;
import com.github.TKnudsen.infoVis.view.visualChannels.position.IPositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunction;
import com.github.TKnudsen.infoVis.view.visualChannels.position.PositionEncodingFunctionListener;

/**
 * <p>
 * Basic bar chart painter
 * </p>
 *
 * @version 2.14
 * @since 2016
 */
public abstract class BarChartPainter extends ChartPainter
		implements IClickSelection<Integer>, IRectangleSelection<Integer>, ISelectionVisualizer<Integer>, ITooltip {

	// external attributes
	protected List<? extends Number> data = null;
	protected List<Color> colors;
	/** The baseline value bars grow from (default 0). With negative data this becomes the diverging axis. */
	private Number minValue = 0.0;
	/**
	 * Whether the baseline is always inside the value domain. True (default) makes the chart diverging
	 * whenever the data straddles the baseline (e.g. negative values with baseline 0): bars grow to both
	 * sides of the baseline. False maps the pure data range, ignoring the baseline for the domain.
	 */
	private boolean anchorBaselineInDomain = true;

	/** Stroke of the baseline (zero) line drawn when the baseline sits inside the domain (diverging). */
	private BasicStroke baselineStroke = new BasicStroke(2.0f);
	/** Paint of the baseline line; null derives a visible default from the foreground. */
	private Paint baselinePaint = null;
	/** Whether to draw the baseline line at all (useful to draw it once across overlaid painters). */
	private boolean drawBaseline = true;

	// visuals
	private boolean fillBars = true;
	private boolean drawBarOutlines = true;
	private boolean toolTipping = true;
	private double gridSpacing = Double.NaN;
	private BasicStroke lineStroke = DisplayTools.standardStroke;
	private Paint selectionPaint = null;

	// bar painters
	List<BarPainter> barPainters;

	private IPositionEncodingFunction positionEncodingFunction;
	protected boolean externalPositionEncodingFunction = false;

	// listening to the positionEncodingFunction
	private final PositionEncodingFunctionListener myPositionEncodingFunctionListener = () -> updatePositionEncoding(
			getRectangle());

	// interaction
	private Function<? super Integer, Boolean> selectedFunction;

	public BarChartPainter(double[] data, Color[] colors) {
		assignFilteredDataAndColors(DataConversion.doubleToList(data), DataConversion.arrayToList(colors));

		initializePositionEncodingFunction();

		initialize();
	}

	public BarChartPainter(Number[] data, Color[] colors) {
		assignFilteredDataAndColors(DataConversion.arrayToList(data), DataConversion.arrayToList(colors));

		initializePositionEncodingFunction();

		initialize();
	}

	public BarChartPainter(Collection<? extends Number> data) {
		List<Color> defaultColors = new ArrayList<>();
		for (int i = 0; i < data.size(); i++)
			defaultColors.add((Color) getPaint());

		assignFilteredDataAndColors(new ArrayList<>(data), defaultColors);

		initializePositionEncodingFunction();

		initialize();
	}

	public BarChartPainter(Collection<? extends Number> data, List<Color> colors) {
		assignFilteredDataAndColors(new ArrayList<>(data), new ArrayList<>(colors));

		initializePositionEncodingFunction();

		initialize();
	}

	/**
	 * Sanity check, mirroring VisualMappingTools.sanityCheckFilter's null/NaN
	 * policy (see also BoxPlotPainter). Not implemented via
	 * VisualMappingTools.sanityCheckFilter directly: unlike the other painters in
	 * this package, a bar chart's data IS the value (no separate
	 * Function&lt;T, Double&gt; mapping) and colors is a second list
	 * positionally tied to it index-for-index -- a plain sanityCheckFilter
	 * call on data alone would silently desynchronize colors from the bars
	 * they used to belong to for every dropped entry after the first.
	 */
	private void assignFilteredDataAndColors(List<? extends Number> rawData, List<Color> rawColors) {
		List<Number> filteredData = new ArrayList<>();
		List<Color> filteredColors = new ArrayList<>();

		for (int i = 0; i < rawData.size(); i++) {
			Number value = rawData.get(i);
			if (value != null && !Double.isNaN(value.doubleValue())) {
				filteredData.add(value);
				filteredColors.add(rawColors.get(i));
			} else
				System.err.println(
						"BarChartPainter: bar value " + value + " did not pass the sanity check and was ignored");
		}

		this.data = filteredData;
		this.colors = filteredColors;
	}

	protected void initializePositionEncodingFunction() {
		StatisticsSupport dataStatistics = new StatisticsSupport(data);

		double dataMin = dataStatistics.getMin();
		double dataMax = dataStatistics.getMax();
		double baseline = minValue == null ? 0.0 : minValue.doubleValue();
		if (!Double.isFinite(dataMin))
			dataMin = baseline;
		if (!Double.isFinite(dataMax))
			dataMax = baseline;

		// Anchor the baseline inside the domain so the chart diverges automatically when the data straddles
		// it (negative values with baseline 0 -> bars to both sides). For purely positive data this yields
		// the historical [0, max] domain unchanged; for purely negative data it yields [min, 0].
		double lower = anchorBaselineInDomain ? Math.min(baseline, dataMin) : dataMin;
		double upper = anchorBaselineInDomain ? Math.max(baseline, dataMax) : dataMax;
		if (!(upper > lower))
			upper = lower + 1.0; // guard a degenerate (empty/constant) range

		this.positionEncodingFunction = new PositionEncodingFunction(lower, upper, 0d, 1d, isInvertedAxis());

		this.positionEncodingFunction.addPositionEncodingFunctionListener(myPositionEncodingFunctionListener);
	}

	protected abstract boolean isInvertedAxis();

	protected void initialize() {
		if (data != null && colors != null && this.data.size() != colors.size())
			throw new ArrayIndexOutOfBoundsException("Data and Colors of unequal length!");

		initializeBarPainters();

		this.setBackgroundPaint(null);
		for (BarPainter barPainter : barPainters)
			barPainter.setBackgroundPaint(null);
	}

	protected abstract void initializeBarPainters();

	@Override
	public void setRectangle(Rectangle2D rectangle) {
		super.setRectangle(rectangle);

		if (!externalPositionEncodingFunction)
			updatePositionEncoding(rectangle);
	}

	protected abstract void updatePositionEncoding(Rectangle2D rectangle);

	/**
	 * Draws only bars whose geometry has been laid out. A selected chart may be
	 * repainted between creation and its first layout, or while its bounds are
	 * cleared during UI changes; neither the bars nor their selection outlines
	 * are drawable in that state.
	 */
	@Override
	public void draw(Graphics2D g2) {
		if (g2 == null || getChartRectangle() == null) return;
		super.draw(g2);

		drawBaselineIfInterior(g2);

		if (barPainters != null)
			for (int i = 0; i < barPainters.size(); i++) {
				BarPainter barPainter = barPainters.get(i);
				if (barPainter.getBarRectangle() == null) continue;

				barPainter.draw(g2);

				boolean selected = false;
				if (selectedFunction != null && selectedFunction.apply(i))
					selected = true;

				if (selected) {
					if (selectionPaint == null) {
						System.err.println("BarChartPainter: no selection paint defined, using border color");
						g2.setStroke(DisplayTools.thickStroke);
						g2.setPaint(getBorderPaint());
					} else
						g2.setPaint(getSelectionPaint());
					g2.draw(barPainter.getBarRectangle());
				}
			}
	}

	/**
	 * Draws the baseline (e.g. zero) line when it sits strictly inside the value domain, i.e. when the
	 * chart is diverging. For a one-sided domain (all values on one side of the baseline) nothing is drawn,
	 * keeping the classic appearance.
	 */
	private void drawBaselineIfInterior(Graphics2D g2) {
		if (!drawBaseline || positionEncodingFunction == null || getChartRectangle() == null)
			return;
		Number lowerWorld = positionEncodingFunction.getMinWorldValue();
		Number upperWorld = positionEncodingFunction.getMaxWorldValue();
		if (lowerWorld == null || upperWorld == null)
			return;
		double lower = lowerWorld.doubleValue();
		double upper = upperWorld.doubleValue();
		double baseline = minValue == null ? 0.0 : minValue.doubleValue();
		double eps = Math.abs(upper - lower) * 1e-6;
		if (!(baseline > lower + eps && baseline < upper - eps))
			return;

		java.awt.Stroke oldStroke = g2.getStroke();
		Paint oldPaint = g2.getPaint();
		g2.setStroke(baselineStroke);
		g2.setPaint(baselinePaint != null ? baselinePaint
				: (getBorderPaint() != null ? getBorderPaint() : Color.LIGHT_GRAY));
		drawBaseline(g2, positionEncodingFunction.apply(baseline));
		g2.setStroke(oldStroke);
		g2.setPaint(oldPaint);
	}

	/**
	 * Draws the baseline line at the given value-axis pixel. Orientation-specific: a horizontal chart
	 * draws a vertical line, a vertical chart a horizontal one. Default: nothing (one-sided charts).
	 *
	 * @param g2             the graphics context
	 * @param valueAxisPixel the pixel position of the baseline along the value axis
	 */
	protected void drawBaseline(Graphics2D g2, double valueAxisPixel) {
		// orientation-specific; overridden by horizontal/vertical painters
	}

	/**
	 * convenient method, for tool tips, etc.
	 *
	 * @return
	 */
	public List<? extends Number> getData() {
		return Collections.unmodifiableList(data);
	}

	/**
	 * The current on-screen rectangle of each bar, in bar order -- the same
	 * rectangles the bars themselves fill/outline. Lets a composed, sibling
	 * painter (e.g. {@link ErrorBarChartPainter}) align itself to the bars
	 * without duplicating this chart's layout math.
	 *
	 * @return unmodifiable list of bar rectangles, or an empty list if bars
	 *         haven't been laid out yet
	 */
	public List<Rectangle2D> getBarRectangles() {
		if (barPainters == null)
			return Collections.emptyList();

		List<Rectangle2D> rectangles = new ArrayList<>(barPainters.size());
		for (BarPainter barPainter : barPainters)
			rectangles.add(barPainter.getBarRectangle());

		return Collections.unmodifiableList(rectangles);
	}

	@Override
	public ChartPainter getTooltip(Point p) {
		for (BarPainter painter : barPainters) {
			ChartPainter tooltip = painter.getTooltip(p);
			if (tooltip != null)
				return tooltip;
		}

		return null;
	}

	/** Hit-testing skips bars without layout geometry, including during UI rebuilds. */
	@Override
	public List<Integer> getElementsAtPoint(Point p) {
		if (p == null)
			return null;

		List<Integer> indices = new ArrayList<>();
		if (getChartRectangle() == null) return indices;

		if (barPainters != null)
			for (int i = 0; i < barPainters.size(); i++) {
				BarPainter barPainter = barPainters.get(i);
				Rectangle2D bounds = barPainter.getBarRectangle();
				if (bounds != null && bounds.contains(p))
					indices.add(new Integer(i));
			}

		return indices;
	}

	@Override
	public List<Integer> getElementsInRectangle(RectangularShape rectangle) {
		if (rectangle == null)
			return null;

		List<Integer> indices = new ArrayList<>();
		if (getChartRectangle() == null) return indices;

		if (barPainters != null)
			for (int i = 0; i < barPainters.size(); i++) {
				BarPainter barPainter = barPainters.get(i);
				Rectangle2D bounds = barPainter.getBarRectangle();
				if (bounds != null && rectangle.intersects(bounds))
					indices.add(new Integer(i));
			}

		return indices;
	}

	@Override
	public boolean isToolTipping() {
		return toolTipping;
	}

	@Override
	public void setToolTipping(boolean toolTipping) {
		this.toolTipping = toolTipping;
	}

	public BasicStroke getLineStroke() {
		return lineStroke;
	}

	public void setLineStroke(BasicStroke lineStroke) {
		this.lineStroke = lineStroke;

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setLineStroke(lineStroke);
	}

	public List<Color> getColors() {
		return colors;
	}

	public void setColors(Color[] colors) {
		setColors(colors == null ? null : DataConversion.arrayToList(colors));
	}

	public void setColors(List<Color> colors) {
		if (colors == null) {
			colors = new ArrayList<>();
			for (int i = 0; i < data.size(); i++)
				colors.add(null);
		}

		if (barPainters != null && colors.size() != barPainters.size())
			throw new IllegalArgumentException("InfoVisBarChartPainter: set colors would cause indexing problems");

		this.colors = colors;

		if (barPainters != null)
			for (int i = 0; i < barPainters.size(); i++)
				barPainters.get(i).setPaint(this.colors.get(i));
	}

	@Override
	public void setColor(Color color) {
		super.setPaint(color);

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setPaint(color);
	}

	@Override
	public void setPaint(Paint paint) {
		super.setPaint(paint);

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setPaint(paint);
	}

	public boolean isDrawBarOutlines() {
		return drawBarOutlines;
	}

	public void setDrawBarOutlines(boolean drawBarOutlines) {
		this.drawBarOutlines = drawBarOutlines;

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setDrawBarOutlines(drawBarOutlines);
	}

	public boolean isFillBars() {
		return fillBars;
	}

	public void setFillBars(boolean fillBars) {
		this.fillBars = fillBars;
	}

	public double getGridSpacing() {
		return gridSpacing;
	}

	public void setGridSpacing(double gridSpacing) {
		this.gridSpacing = gridSpacing;
	}

	@Override
	public void setSelectedFunction(Function<? super Integer, Boolean> selectedFunction) {
		this.selectedFunction = selectedFunction;
	}

	@Override
	public void setBackgroundPaint(Paint backgroundColor) {
		super.setBackgroundPaint(backgroundColor);

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setBackgroundPaint(backgroundColor);
	}

	@Override
	public void setBorderPaint(Paint backgroundColor) {
		super.setBorderPaint(backgroundColor);

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setBorderPaint(backgroundColor);
	}

	public IPositionEncodingFunction getPositionEncodingFunction() {
		return positionEncodingFunction;
	}

	public void setPositionEncodingFunction(IPositionEncodingFunction positionEncodingFunction) {
		this.positionEncodingFunction.removePositionEncodingFunctionListener(myPositionEncodingFunctionListener);

		this.positionEncodingFunction = positionEncodingFunction;
		this.positionEncodingFunction.addPositionEncodingFunctionListener(myPositionEncodingFunctionListener);

		this.externalPositionEncodingFunction = true;

		if (barPainters != null)
			for (BarPainter barPainter : barPainters)
				barPainter.setPositionEncodingFunction(positionEncodingFunction);
	}

	public Number getMinValue() {
		return minValue;
	}

	public void setMinValue(Number minValue) {
		this.minValue = minValue;

		reconfigure();
	}

	/** Alias of {@link #setMinValue(Number)}: the value bars grow from and the chart diverges around. */
	public void setBaselineValue(Number baselineValue) {
		setMinValue(baselineValue);
	}

	/** @return whether the baseline is forced inside the value domain (diverging when data straddles it) */
	public boolean isAnchorBaselineInDomain() {
		return anchorBaselineInDomain;
	}

	/**
	 * Sets whether the baseline is forced inside the value domain. True (default) enables automatic
	 * diverging; false maps the pure data range.
	 *
	 * @param anchorBaselineInDomain the flag
	 */
	public void setAnchorBaselineInDomain(boolean anchorBaselineInDomain) {
		this.anchorBaselineInDomain = anchorBaselineInDomain;

		reconfigure();
	}

	/** The baseline (zero) line stroke. */
	public BasicStroke getBaselineStroke() {
		return baselineStroke;
	}

	public void setBaselineStroke(BasicStroke baselineStroke) {
		this.baselineStroke = baselineStroke;
	}

	/** The baseline (zero) line paint; null derives a visible default. */
	public Paint getBaselinePaint() {
		return baselinePaint;
	}

	public void setBaselinePaint(Paint baselinePaint) {
		this.baselinePaint = baselinePaint;
	}

	/** Whether this painter draws the baseline line (set false on all but one of several overlaid painters). */
	public boolean isDrawBaseline() {
		return drawBaseline;
	}

	public void setDrawBaseline(boolean drawBaseline) {
		this.drawBaseline = drawBaseline;
	}

	/** Rebuilds the value domain (unless externally supplied), the bar painters, and the current layout. */
	private void reconfigure() {
		if (!externalPositionEncodingFunction)
			initializePositionEncodingFunction();
		initialize();
		if (getRectangle() != null)
			setRectangle(getRectangle());
	}

	public Paint getSelectionPaint() {
		return selectionPaint;
	}

	public void setSelectionPaint(Paint selectionPaint) {
		this.selectionPaint = selectionPaint;
	}

}
