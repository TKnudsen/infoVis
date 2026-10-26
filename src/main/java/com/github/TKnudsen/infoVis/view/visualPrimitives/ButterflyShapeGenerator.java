package com.github.TKnudsen.infoVis.view.visualPrimitives;

import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * Refines a point cloud's convex hull into a smooth curved outline that
 * "recovers" concavities of the underlying point distribution -- the
 * butterfly plot technique for visualizing large point clouds:
 * </p>
 *
 * <p>
 * Schreck, T., Schuessler, M., Zeilfelder, F., Worm, K.: Butterfly plots for
 * visual analysis of large point cloud data. Proceedings of the 16th
 * International Conference in Central Europe on Computer Graphics,
 * Visualization and Computer Vision (WSCG'08), pp. 33-40, 2008.
 * </p>
 *
 * <p>
 * For each convex hull edge, the algorithm recursively looks for the point
 * (if any) lying furthest inside the hull relative to that edge and bends the
 * outline toward it with a quadratic Bezier curve, as long as doing so
 * "recovers" at least a {@code recovery} fraction of the segment's triangle
 * area (relative to the hull's total area) and the recursion depth budget
 * allows it. The result is a closed curve that hugs the actual point density
 * more tightly than the plain straight-edged convex hull.
 * </p>
 *
 * @version 1.1
 * @since 2017
 */
public class ButterflyShapeGenerator {

	/**
	 * @param points   the point cloud to enclose
	 * @param depth    maximum recursion depth per hull edge -- higher values
	 *                 allow more detailed (but more expensive) refinement
	 * @param recovery fraction (0..1) of a segment triangle's area that a
	 *                 candidate refinement must "recover" (i.e. cut off) to be
	 *                 accepted; higher values yield a shape closer to the plain
	 *                 convex hull, lower values hug the point cloud more tightly
	 * @return the refined (curved) hull shape, or null if fewer than 3 distinct
	 *         points are given
	 */
	public static Path2D generateButterflyHullShape(List<? extends Point2D> points, int depth, double recovery) {
		return generateButterflyHullShape(points, depth, recovery, 0);
	}

	/**
	 * Generates an outline with additional inward curvature toward the sample centroid.
	 * Pull affects quadratic control points after refinement, preserving segment endpoints.
	 * @param points point cloud
	 * @param depth refinement depth
	 * @param recovery area-recovery threshold
	 * @param inwardPull control-point interpolation toward the cloud center, from zero to one
	 * @return curved outline, or null for fewer than three hull vertices
	 */
	public static Path2D generateButterflyHullShape(List<? extends Point2D> points, int depth, double recovery,
			double inwardPull) {
		if (!Double.isFinite(inwardPull) || inwardPull < 0 || inwardPull > 1) {
			throw new IllegalArgumentException("Inward pull must be between zero and one.");
		}
		if (points == null)
			return null;

		List<Point2D> pointList = distinctFinitePoints(points);
		List<Point2D> hull = ConvexHullTools.computeConvexHull(pointList);
		if (hull.size() < 3)
			return null;

		Point2D center = centroid(pointList);
		double areaThreshold = recovery * polygonArea(hull);

		List<Point2D[]> curveSegments = new ArrayList<>();

		int n = hull.size();
		for (int i = 0; i < n; i++) {
			Point2D p1 = hull.get(i);
			Point2D p2 = hull.get((i + 1) % n);

			Path2D.Double segment = new Path2D.Double();
			segment.moveTo(center.getX(), center.getY());
			segment.lineTo(p1.getX(), p1.getY());
			segment.lineTo(p2.getX(), p2.getY());
			segment.closePath();

			Line2D.Double segmentLine = new Line2D.Double(p1, p2);

			refineSegment(segment, segmentLine, center, pointList, 0, depth, areaThreshold, curveSegments);
		}

		return toPath(curveSegments, center, inwardPull);
	}

	private static Path2D toPath(List<Point2D[]> curveSegments, Point2D center, double inwardPull) {
		if (curveSegments.isEmpty())
			return null;

		GeneralPath path = new GeneralPath();
		Point2D start = curveSegments.get(0)[0];
		path.moveTo(start.getX(), start.getY());

		for (Point2D[] segment : curveSegments) {
			double controlX = segment[1].getX() + inwardPull * (center.getX() - segment[1].getX());
			double controlY = segment[1].getY() + inwardPull * (center.getY() - segment[1].getY());
			path.quadTo(controlX, controlY, segment[2].getX(), segment[2].getY());
		}

		path.closePath();
		return path;
	}

	/**
	 * Recursively refines one hull-edge triangle (apex = center, base =
	 * segmentLine) into one or more quadratic-curve segments, appending each
	 * accepted {@code [from, controlPoint, to]} triple to {@code out}.
	 */
	private static void refineSegment(Path2D.Double segmentTriangle, Line2D.Double segmentLine, Point2D center,
			List<Point2D> pointSet, int currentDepth, int maxDepth, double areaThreshold, List<Point2D[]> out) {

		List<Point2D> containedPoints = pointsInside(segmentTriangle, pointSet);
		Point2D controlPoint = closestPointToLine(containedPoints, segmentLine);
		if (controlPoint == null)
			controlPoint = center;

		if (controlPoint.equals(center) || currentDepth >= maxDepth) {
			out.add(new Point2D[] { new Point2D.Double(segmentLine.x1, segmentLine.y1), controlPoint,
					new Point2D.Double(segmentLine.x2, segmentLine.y2) });
			return;
		}

		Path2D.Double leftTriangle = new Path2D.Double();
		leftTriangle.moveTo(center.getX(), center.getY());
		leftTriangle.lineTo(segmentLine.x1, segmentLine.y1);
		leftTriangle.lineTo(controlPoint.getX(), controlPoint.getY());
		leftTriangle.closePath();
		Line2D.Double leftLine = new Line2D.Double(segmentLine.x1, segmentLine.y1, controlPoint.getX(),
				controlPoint.getY());
		double leftAreaReduction = curveAreaReduction(leftLine, closestOrCenter(pointsInside(leftTriangle, pointSet),
				leftLine, center));

		Path2D.Double rightTriangle = new Path2D.Double();
		rightTriangle.moveTo(center.getX(), center.getY());
		rightTriangle.lineTo(controlPoint.getX(), controlPoint.getY());
		rightTriangle.lineTo(segmentLine.x2, segmentLine.y2);
		rightTriangle.closePath();
		Line2D.Double rightLine = new Line2D.Double(controlPoint.getX(), controlPoint.getY(), segmentLine.x2,
				segmentLine.y2);
		double rightAreaReduction = curveAreaReduction(rightLine,
				closestOrCenter(pointsInside(rightTriangle, pointSet), rightLine, center));

		if (leftAreaReduction + rightAreaReduction >= areaThreshold) {
			refineSegment(leftTriangle, leftLine, center, containedPoints, currentDepth + 1, maxDepth, areaThreshold,
					out);
			refineSegment(rightTriangle, rightLine, center, containedPoints, currentDepth + 1, maxDepth,
					areaThreshold, out);
		} else
			out.add(new Point2D[] { new Point2D.Double(segmentLine.x1, segmentLine.y1), controlPoint,
					new Point2D.Double(segmentLine.x2, segmentLine.y2) });
	}

	private static Point2D closestOrCenter(List<Point2D> points, Line2D.Double line, Point2D center) {
		Point2D p = closestPointToLine(points, line);
		return p != null ? p : center;
	}

	/** points strictly inside the given triangle, excluding points ON its boundary */
	private static List<Point2D> pointsInside(Path2D.Double triangle, List<Point2D> pointSet) {
		List<Point2D> result = new ArrayList<>();
		if (pointSet == null)
			return result;
		for (Point2D p : pointSet)
			if (triangle.contains(p))
				result.add(p);
		return result;
	}

	/**
	 * @return the point in {@code points} closest to {@code line} (by
	 *         perpendicular distance), excluding points that lie on the line or
	 *         coincide with one of its endpoints; null if none qualify
	 */
	private static Point2D closestPointToLine(List<Point2D> points, Line2D.Double line) {
		if (points == null)
			return null;

		Point2D best = null;
		double bestDist = Double.MAX_VALUE;

		for (Point2D p : points) {
			if (line.contains(p) || line.getP1().equals(p) || line.getP2().equals(p))
				continue;

			double dist = line.ptLineDist(p);
			if (dist < bestDist) {
				bestDist = dist;
				best = p;
			}
		}

		return best;
	}

	/** drops null points and points with non-finite coordinates, matching {@code ConvexHullTools}' own input contract */
	private static List<Point2D> distinctFinitePoints(List<? extends Point2D> points) {
		List<Point2D> result = new ArrayList<>();
		for (Point2D p : points)
			if (p != null && Double.isFinite(p.getX()) && Double.isFinite(p.getY()))
				result.add(p);
		return result;
	}

	private static Point2D centroid(List<Point2D> points) {
		double x = 0;
		double y = 0;
		for (Point2D p : points) {
			x += p.getX();
			y += p.getY();
		}
		return new Point2D.Double(x / points.size(), y / points.size());
	}

	private static double polygonArea(List<Point2D> polygon) {
		double area = 0;
		int n = polygon.size();
		for (int i = 0; i < n; i++) {
			Point2D p1 = polygon.get(i);
			Point2D p2 = polygon.get((i + 1) % n);
			area += p1.getX() * p2.getY() - p2.getX() * p1.getY();
		}
		return Math.abs(area) / 2.0;
	}

	/** area "cut off" by bending the line toward the control point, via a quadratic-curve/line loop */
	private static double curveAreaReduction(Line2D.Double line, Point2D controlPoint) {
		GeneralPath path = new GeneralPath();
		path.moveTo(line.getP1().getX(), line.getP1().getY());
		path.quadTo(controlPoint.getX(), controlPoint.getY(), line.getP2().getX(), line.getP2().getY());
		path.lineTo(line.getP1().getX(), line.getP1().getY());
		path.closePath();
		return rasterArea(path);
	}

	/**
	 * Rasterized area of a shape, matching the legacy pixel-counting approach
	 * (robust for self-touching curves). Cost is proportional to the shape's
	 * pixel-space bounding box, which can span most of the chart in sparse
	 * regions (where the control point falls back to the global centroid) --
	 * called once per recursion candidate, so a high {@code depth} on a large,
	 * sparse point cloud is noticeably more expensive than on a dense one.
	 */
	private static double rasterArea(GeneralPath path) {
		Rectangle2D bounds = path.getBounds2D();
		int width = (int) Math.ceil(bounds.getWidth()) + 1;
		int height = (int) Math.ceil(bounds.getHeight()) + 1;
		if (width <= 0 || height <= 0)
			return 0;

		int area = 0;
		for (int x = 0; x < width; x++)
			for (int y = 0; y < height; y++)
				if (path.contains(bounds.getX() + x, bounds.getY() + y))
					area++;

		return area;
	}

}
