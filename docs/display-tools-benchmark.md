# DisplayTools benchmark

`DisplayToolsBenchmark` is an executable class in `src/test/java`, separate from
unit tests and the published library. It checks that every public static
`DisplayTools` overload has an explicitly registered case. Calls in timed loops
are ordinary Java calls; reflection only checks coverage before measurement.

From the infoVis repository root (PowerShell):

```powershell
mvn -o test-compile
java -Djava.awt.headless=true -cp 'target/test-classes;target/classes' com.github.TKnudsen.infoVis.view.tools.DisplayToolsBenchmark benchmarks/display-tools 20000 3 5
```

Positional arguments are history root directory, operations per batch, warmup batches,
and measured batches. Counts must be positive. The defaults are
`benchmarks/display-tools`, 20000, 3, 5. Each execution creates a new subdirectory
using its local start time in `yyyy-MM-dd HH-mm-ss-SSS` format. All five outcome
files share that timestamp prefix, for example:

```text
benchmarks/display-tools/2026-10-16 14-12-34-001/
  2026-10-16 14-12-34-001 summary.csv
  2026-10-16 14-12-34-001 batches.csv
  2026-10-16 14-12-34-001 cases.csv
  2026-10-16 14-12-34-001 environment.properties
  2026-10-16 14-12-34-001 gallery.png
```

The default history directory is Git-ignored and outside `target`, so Maven Clean
preserves it. Runs accumulate until explicitly deleted. A numeric folder suffix
resolves identical timestamps without overwriting an earlier run. The timestamp
and local timezone are also recorded in the metadata. Custom history roots follow
the same naming policy; their Git ignore and cleanup rules depend on their location.
 No external dependencies
are needed at runtime beyond the JDK and the two compiled class directories.
Run from the repository root so the recorded Git revision and working status
identify the measured source. A dirty working tree is recorded explicitly.

## Experiment

Each case runs against a 256 x 256 `TYPE_INT_ARGB` image with a white background,
standard SrcOver compositing, a 1.5-pixel stroke and a fixed logical font. Shape
and text antialiasing are both off in one pass and on in another. Other rendering
hints retain Java2D defaults. This measures software/offscreen rendering; it does
not establish performance on a visible Swing window, printer, GPU or SVG backend.

The fixed-seed population has 256 inputs: fractional positions, several sizes,
angles, positive/negative curvature, both fill/outline and closed/open paths,
opaque/translucent paints, ASCII/German text, and paths with 3, 16 or 128 vertices.
Path lengths are mixed within each path case. Inputs, boxed Number coordinates,
colors, strings, strokes and contexts are created outside timed sections.
Invalid/null argument handling is the responsibility of correctness tests.

Each case warms up independently before measurement. Inputs and the same image
are reused within a case; the image is cleared between batches, outside timing.
A pixel checksum is consumed after each batch, and returned shapes/objects are
published to a volatile sink. The sink introduces overhead in getter/shape-creation
cases; interpret these separately from drawing. GC is not forced between batches.
Text/font and shape caches can be populated during warmup.

`baseline` measures the same input dispatch loop without drawing. It is reported
separately, never automatically subtracted. `scene.96-draw-calls` renders 16 groups
of circle, line, rectangle, arrowhead, text and path operations. Its unit is one
complete scene (96 public drawing calls), not one primitive. Scene timing includes
paint changes and translation of the small paths into their respective groups.
The scene uses compact labels and paths so each group remains readable.

## Outputs

The following base filenames all receive the shared timestamp prefix:

- `cases.csv`: stable case names mapped to the exact public overload signatures.
- `batches.csv`: elapsed nanoseconds, nanoseconds/operation, operations/second,
  current-thread allocated bytes and bytes/operation, JVM-wide GC count/time.
- `summary.csv`: median, minimum, maximum and population standard deviation of
  batch-average nanoseconds/operation, plus median allocated bytes/operation.
- `environment.properties`: Java/VM/OS, JVM arguments, heap limit, processors,
  Git revision/status, seed, rendering settings and run sizes.
- `gallery.png`: untimed antialiased overview with four input samples per case.
  Getter and baseline panels are intentionally blank; returned diamond geometry is drawn outside measurement. This is a visual aid,
  not an image-equality or correctness assertion.

Allocation uses optional `com.sun.management.ThreadMXBean` counters. Unsupported
or inaccessible allocation counters produce `NA`, never zero. Counters measure
managed allocations on the calling thread, excluding other rendering threads and
native memory. GC counters are JVM-wide and may include activity unrelated to an
individual case. Byte measurements bracket the timer calls as well as the loop.
Retained heap size is deliberately not estimated from before/after heap usage.

## Comparing revisions

Use the same machine, JDK, JVM options, fonts, image format and settings. Close
CPU-heavy applications. Run each revision in at least three fresh JVM processes;
compare medians and batch variation, rather than treating one run as decisive.
Increase iterations or warmup counts if fast-case measurements remain noisy.
Cases run sequentially in a fixed order; independent processes help expose order,
JIT and GC variation, but this harness is not a full statistical benchmark system.
Do not apply automatic speed thresholds to normal CI tests.

Inspect gallery output and run relevant correctness tests before accepting an
improvement. For geometry storage and allocation improvements, compare both time
and bytes/operation. An implementation that silently omits drawing is not faster
in any useful sense.

The small `DisplayToolsBenchmarkTest` verifies complete execution, report structure
and a nonempty gallery; it does not judge rendering semantics or performance.

## Float geometry API

The benchmark includes all 47 public overloads: float and retained double
variants have separate cases. Deprecated double point and rounded-rectangle cases
use explicit double arguments so Java continues to select the intended overload.
New float cases use float arguments and arrays, without per-operation conversions.

Prefer float coordinates and `Path2D.Float` for fractional drawing. Scalar float
variants exist for points, rectangles, rounded rectangles, lines with a stroke
width, paths, polylines and rotated text. Integer raster primitives remain valid.
Generic Shape and Rectangle2D overloads continue to accept existing geometry.

All six public overloads with double parameters or double arrays are deprecated
and retain their implementations. They remain callable. When recompiling a caller
whose arguments are already floats, Java can select the new float overload;
explicit double arguments keep the double version when its precision is needed.
`drawCube` with float arcs converts rectangle bounds to float, even when given
Rectangle2D.Double. Rotated text accepts a float angle in radians and widens it
only when invoking Java2D's transform API.

Point overloads taking int coordinates retain their diameter convention. Both
float and double `drawPoint` overloads take a radius. `drawCircle` consistently
takes a diameter. Float paths use the common prefix of mismatched arrays and do
nothing for fewer than two points; filling does not also stroke an outline.
`drawPolyline` draws straight segments with the current paint and stroke.

## Focused arrow measurements

To measure arrow methods only, pass the following JVM property before the class
name (or in Eclipse's VM arguments):

```text
-DdisplayToolsBenchmark.cases=drawArrow,drawCurvedArrow
```

The comma-separated values are case-name prefixes. Full API coverage is checked
before filtering, so a focused run does not hide missing registrations. The filter
and runtime classpath are recorded in `environment.properties`. Without the
property every case runs, including the mixed scene.

Arrowheads use one shared sine/cosine pair, direct float control-point rotation,
and a capacity-sized `Path2D.Float`; there are no temporary coordinate arrays.
Straight arrows reuse that direction for the shaft. Curved arrows retain their
curve construction and use the same optimized head and a smaller curve buffer.
Rendering compatibility checks compare against a fixed reference across rotation,
size, curvature and stroke types. Tiny raster-boundary differences are permitted
for float rounding (two opaque-pixel equivalents or 2% of reference coverage,
whichever is greater); these checks do not assert byte-identical raster output.

## Rendering-hint preset cases

`hints.quality`, `hints.balanced-quality` and `hints.speed` measure applying a preset to a graphics context.
They measure configuration cost, not the speed of drawing with that preset. Both
are registered in the public API coverage check. The antialiasing column describes
the initial context; a preset case intentionally overrides its configured hints,
so the final quality/speed settings are the same in both initial-AA passes.
The gallery draws sample circles, diagonal lines and text after applying each
preset, outside measurement. Other cases keep their original rendering settings unless an explicit whole-context
preset override is selected.

For preset settings and scoped usage, see [rendering hints](rendering-hints.md).

## Drawing under a rendering preset

Use one of these JVM properties to apply a preset once to each graphics context,
before warmup and measurement:

```text
-DdisplayToolsBenchmark.preset=quality
-DdisplayToolsBenchmark.preset=speed
-DdisplayToolsBenchmark.preset=quality-bilinear
-DdisplayToolsBenchmark.preset=balanced
-DdisplayToolsBenchmark.preset=maximum-quality
```

The default is `default`, preserving the original antialiasing-on/off experiment.
`balanced` and `quality-bilinear` both select the recommended
`setRenderingHintsForQuality` preset (bilinear). `quality` retains its original
bicubic benchmark meaning, with `maximum-quality` as an explicit alias. Thus old
quality-versus-speed measurements remain comparable. The legacy `hints.quality`
case still measures MaximumQuality; `hints.balanced-quality` measures the
recommended Quality method.
The selected preset is recorded as `rendering.preset`. The `antialias` CSV column
still identifies the initial context pass; explicit presets override that state,
so both passes then use the same final preset. Avoid interpreting them as two
independent rendering policies.

For a focused comparison, also select `-DdisplayToolsBenchmark.cases=scene.,image.`.
`scene.96-draw-calls` is a complete mixed scene including opaque/translucent colors,
text and vector geometry. `image.scaled` draws one prebuilt opaque 64 x 48 image,
with gradients and a checker pattern, into varied destination sizes/positions.
Image creation, preset application and clearing between batches are untimed.
These cases measure actual drawing under the preset, unlike `hints.*` cases,
which measure applying the preset itself.
