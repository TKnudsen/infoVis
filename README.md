# infoVis

Information Visualization library for the visual-interactive analysis of data - with a selection of visual encodings, chart types and interaction designs.

## Architecture

The library is organized under `com.github.TKnudsen.infoVis`, split roughly into a rendering layer and a data/window layer:

- **`view/painters/`** - stateless, `Graphics2D`-based renderers for individual chart types (scatterplot, barchart, boxplot, piechart, donutchart, parallelCoordinates, trajectory, radial, number, string, grid, axis, ...) plus shared drawing primitives.
- **`view/panels/`** - interactive Swing `JPanel` wrappers around the painters above, adding selection, zoom/pan, tooltips and axis handling on top of the pure rendering logic. Mostly one subpackage per chart type, mirroring `view/painters/`; a few panel-level distinctions don't have a painter-side counterpart, e.g. `barchart` (categorical bar charts) and `histogram` (numeric distributions) are separate panel packages sharing the same `painters/barchart` rendering classes, with their common panel infrastructure factored into `bins`.
- **`view/visualChannels/`** - encoding functions that map data to visual variables: `color/` (including the `colormaps/` collection - quantitative, qualitative and bivariate color maps), `position/` and `size/`.
- **`view/interaction/`** - selection models, mouse/lasso selection handlers, sliders and other interactive controls used by the panels, including `labeling/` - a human-in-the-loop workflow for mapping raw category strings to a controlled alphabet (with persistence and optional ChatGPT-assisted suggestions).
- **`view/viewTransformation/`** - dimensionality reduction and coordinate transformation pipelines feeding position-encoded views (e.g. scatterplots).
- **`view/table/`**, **`view/gpu/`** - table-based views, and GPU-accelerated (JOGL) variants of selected panels for large data volumes.
- **`view/ui/`**, **`view/tools/`**, **`view/chartLayouts/`**, **`view/frames/`** - theming, shared utilities, multi-chart layout helpers, and standalone frame/window utilities (including SVG export).
- **`view/views/`** - higher-level, composite views built from multiple panels.
- **`data/`** - supporting data model classes.

## Installation

Maven:

```xml
<dependency>
    <groupId>com.github.tknudsen</groupId>
    <artifactId>info-vis</artifactId>
    <version>0.1.0</version>
</dependency>
```

## Quick start

Building a scatterplot panel with 200 random points, colored by a quantitative colormap:

```java
import java.awt.Paint;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;

import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlot;
import com.github.TKnudsen.infoVis.view.panels.scatterplot.ScatterPlots;
import com.github.TKnudsen.infoVis.view.visualChannels.color.colormaps.quantitative.AbstractColorMap1D;
import com.github.TKnudsen.infoVis.view.visualChannels.color.colormaps.quantitative.impl.RainbowColorMap;

public class QuickStart {
    public static void main(String[] args) {
        List<Double[]> points = new ArrayList<>();
        List<Paint> colors = new ArrayList<>();

        AbstractColorMap1D colorMap = (AbstractColorMap1D) RainbowColorMap.getInstance();

        for (int i = 0; i < 200; i++) {
            double x = Math.random();
            double y = Math.random();
            points.add(new Double[] { x, y });
            colors.add(colorMap.getColor((float) x));
        }

        // ScatterPlot is a JPanel; ScatterPlots also wires up click/rectangle/lasso selection
        ScatterPlot<Double[]> scatterPlot = ScatterPlots.createForDoubles(points, colors);

        JFrame frame = new JFrame("infoVis ScatterPlot");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.getContentPane().add(scatterPlot);
        frame.setSize(600, 600);
        frame.setVisible(true);
    }
}
```

`ScatterPlots.createForDoubles(...)` is the simplest of several factory methods in `ScatterPlots` - `create(...)` exposes the general form (custom position/color mapping functions, an explicit `SelectionModel`), and `createForDoublesGPU(...)`/`createGPU(...)` build the JOGL-backed GPU variant for larger point counts.

## Rendering benchmark

The executable DisplayToolsBenchmark measures all public DisplayTools overloads,
allocation and a representative scene. See [benchmark instructions](docs/display-tools-benchmark.md).

For interactive Java2D views, use `DisplayTools.setRenderingHintsForQuality(g2)`
for smooth text and geometry with bilinear image interpolation. Explicit bicubic
and low-detail alternatives are documented in [rendering hints](docs/rendering-hints.md).


## Optional scatterplot regression overlay

An existing CPU `ScatterPlot<T>` can receive an ordinary least-squares line
and annotation without using a specialized panel or subclass:

```java
var regression = ScatterPlots.addLinearRegression(scatterPlot);
regression.setDrawAnnotation(true);
regression.setLineStroke(new BasicStroke(2.0f));
regression.setVisible(false);
regression.setVisible(true);
var result = regression.getResult();
regression.close(); // Detach the painter and mapping listener.
```

`ScatterPlotRegression<T>` is the configurable attachment;
`ScatterPlotRegressionPainter` is a normal `ChartPainter` overlay, and
`LinearRegressionResult` is its immutable numerical snapshot. The fit uses
Commons Math OLS with an intercept. The annotation reports slope, intercept,
R², finite sample count and excluded sample count. R² describes the fitted
sample, not predictive performance on unseen observations; its sign does not
express trend direction, so the slope is shown as well. Constant x or too few
observations yield an unavailable fit; constant y yields an undefined R².

Fitting happens on attachment, explicit `refresh()`, and the panel's
`setWorldPositionMappings(...)` event. Painting, resizing, selection, axis-range
changes, zoom and pan never refit. The painter obtains current axis transformations
when drawing and clips the line to the plot rectangle, with no extrapolation
beyond the observed x range. Externally mutated observations or stateful mapping
closures require `regression.refresh()`. Configure attachments on the EDT.

If the display mappings clamp points to percentile bounds, supply original
values separately, in exactly the same axis units:

```java
var regression = ScatterPlots.addLinearRegression(scatterPlot, originalX, originalY);
```

The custom mappings bypass display-only clipping; they must not switch to other
units or a different rank encoding. Fits use all finite observations supplied by
the host scatterplot, regardless of selection or current viewport. The factory's
ordinary data-sanity filtering still applies before attachment.

Run `com.github.TKnudsen.infoVis.view.panels.scatterplot.test.ScatterPlotRegressionTester`
for a linked four-panel gallery with positive, negative, weak and outlier-heavy
relationships and independent overlay toggles. Run the regression tests with
`mvn -o -Djava.awt.headless=true -Dtest=ScatterPlotRegressionTest test`.
