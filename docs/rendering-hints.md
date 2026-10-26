# Rendering-hint presets

For normal interactive visualization, use:

```java
DisplayTools.setRenderingHintsForQuality(g2);
```

This keeps smooth shapes and text, fractional geometry/text metrics, and uses
bilinear image interpolation. Apply it once per view context, before measuring
text and drawing. The DisplayTools interactive demo uses this preset.

| Preset | Shapes and text | Image interpolation | Intended use |
|---|---|---|---|
| `setRenderingHintsForQuality` | Antialiased | Bilinear | Recommended interactive visualization |
| `setRenderingHintsForMaximumQuality` | Antialiased | Bicubic | Explicit bicubic image reconstruction |
| `setRenderingHintsForMaximumSpeed` | Unsmoothed | Nearest neighbor | Explicit low-detail mode after workload-specific measurement |

MaximumQuality retains its established bicubic behavior. The low-detail preset is
available for specialized workloads; its name does not guarantee it is fastest.
No application-wide rendering policy is changed automatically by this library.

## Evidence and scope

On Java 21 / Windows 11, three fresh JVM runs per configuration gave these median
operation times in the supplied offscreen BufferedImage benchmark:

| Workload | Bicubic quality | Low detail / nearest neighbor | Bilinear quality |
|---|---:|---:|---:|
| Mixed scene, 96 drawing calls | 255 us | 430 us | 251 us |
| One varied image-scaling operation | 90.2 us | 8.6 us | 24.7 us |

These measurements motivate the recommended preset; they are not promises for
other backends or workloads. Source images were opaque 64 x 48 pixels, with varied
destination sizes. The scene included opaque/translucent paints, text and vectors.

## Other settings

Both quality presets request quality alpha/color rendering, shape/text
antialiasing, fractional text metrics, dithering where needed and pure subpixel
stroke geometry. Text antialiasing does not force an LCD subpixel layout.
Fractional metrics can change measured text widths: measure and render text with
the same settings. Pure strokes preserve coordinates; a pixel-oriented view may
choose `VALUE_STROKE_NORMALIZE` afterward for crisp aligned thin lines.

The low-detail preset requests fast alpha/color rendering, disables shape/text
antialiasing, fractional text metrics and dithering, and leaves stroke adjustment
to the backend's default policy. Nearest neighbor can be appropriate for discrete
image data independently of performance.

All presets merge their settings into the existing hints and preserve unrelated
hints, paint, stroke, font, transform, clip, composite and background. Null is a
no-op. Private immutable preset maps are reused. Backends may ignore hints; see
the [Java RenderingHints contract](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/RenderingHints.html).

## Scope changes to one view

Presets persist on the supplied context. Use a child context to keep parent
settings intact:

```java
Graphics2D viewGraphics = (Graphics2D) g2.create();
try {
	DisplayTools.setRenderingHintsForQuality(viewGraphics);
	// Measure and render the view using viewGraphics.
} finally {
	viewGraphics.dispose();
}
```

The [benchmark](display-tools-benchmark.md) supports both preset-application cost
and actual drawing comparisons, with timestamped reports and preview galleries.
