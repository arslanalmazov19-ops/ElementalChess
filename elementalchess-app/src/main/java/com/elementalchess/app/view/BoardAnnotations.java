package com.elementalchess.app.view;

import com.elementalchess.engine.model.Position.Square;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class BoardAnnotations {
    private static final Color GOLD = Color.web("#E4BA55", 0.80);
    private static final Color ARROW_EDGE = Color.web("#392B22", 0.70);
    private static final Color SEAL = Color.web("#914E62", 0.74);

    private final Set<Arrow> arrows = new LinkedHashSet<>();
    private final Set<Square> marks = new LinkedHashSet<>();

    void toggleArrow(Square from, Square to) {
        if (!from.equals(to)) {
            toggle(arrows, new Arrow(from, to));
        }
    }

    void toggleMark(Square square) {
        toggle(marks, square);
    }

    List<Arrow> arrows() {
        return List.copyOf(arrows);
    }

    List<Square> marks() {
        return List.copyOf(marks);
    }

    void clear() {
        arrows.clear();
        marks.clear();
    }

    private static <T> void toggle(Set<T> values, T value) {
        if (!values.remove(value)) {
            values.add(value);
        }
    }

    static void drawSeal(GraphicsContext graphics, Point2D center, int square, boolean occupied) {
        double offset = occupied ? 0.31 * square : 0;
        double x = center.getX() - offset;
        double y = center.getY() - offset;
        double radius = square * (occupied ? 0.082 : 0.12);
        double corner = radius * 0.43;
        double[] xs = {x - corner, x + corner, x + radius, x + radius,
                x + corner, x - corner, x - radius, x - radius};
        double[] ys = {y - radius, y - radius, y - corner, y + corner,
                y + radius, y + radius, y + corner, y - corner};

        graphics.setStroke(SEAL);
        graphics.setLineWidth(Math.max(1, square * 0.025));
        graphics.strokePolygon(xs, ys, xs.length);
        graphics.setFill(SEAL);
        double core = radius * 0.3;
        graphics.fillPolygon(new double[]{x, x + core, x, x - core},
                new double[]{y - core, y, y + core, y}, 4);
    }

    static void drawArrow(GraphicsContext graphics, Point2D start, Point2D bend, Point2D end,
                          int square, boolean preview) {
        int pixelSize = Math.max(2, (int) Math.round(square / 22.0));
        Set<Pixel> ink = arrowPixels(start, bend, end, square, pixelSize);

        graphics.save();
        graphics.setGlobalAlpha(preview ? 0.64 : 1);
        paintPixels(graphics, ink, pixelSize, ARROW_EDGE, 1);
        paintPixels(graphics, ink, pixelSize, GOLD, 0);
        graphics.restore();
    }

    static Set<Pixel> arrowPixels(Point2D start, Point2D bend, Point2D end, int square, int pixelSize) {
        Point2D firstDirection = (bend == null ? end : bend).subtract(start).normalize();
        Point2D lastDirection = end.subtract(bend == null ? start : bend).normalize();
        Pixel origin = Pixel.at(start.add(firstDirection.multiply(square * 0.16)), pixelSize);
        Pixel tip = Pixel.at(end.subtract(lastDirection.multiply(square * 0.12)), pixelSize);
        double headLength = square * 0.22;
        Pixel join = Pixel.at(tip.center(pixelSize).subtract(lastDirection.multiply(headLength * 0.83)), pixelSize);

        var ink = new LinkedHashSet<Pixel>();
        if (bend == null) {
            rasterLine(ink, origin, join);
        } else {
            Pixel corner = Pixel.at(bend, pixelSize);
            rasterLine(ink, origin, corner);
            rasterLine(ink, corner, join);
        }
        rasterHead(ink, tip, lastDirection, pixelSize, headLength, square * 0.12);
        return ink;
    }

    private static void rasterLine(Set<Pixel> ink, Pixel from, Pixel to) {
        int x = from.x();
        int y = from.y();
        int dx = Math.abs(to.x() - x);
        int dy = Math.abs(to.y() - y);
        int sx = Integer.compare(to.x(), x);
        int sy = Integer.compare(to.y(), y);
        int error = dx - dy;
        ink.add(from);
        while (x != to.x() || y != to.y()) {
            int twice = 2 * error;
            boolean stepX = twice > -dy;
            boolean stepY = twice < dx;
            if (stepX) {
                error -= dy;
                x += sx;
            }
            if (stepY) {
                if (stepX) {
                    // Bridge diagonal steps so the gold edge is continuous at pixel scale.
                    ink.add(new Pixel(x, y));
                }
                error += dx;
                y += sy;
            }
            ink.add(new Pixel(x, y));
        }
    }

    private static void rasterHead(Set<Pixel> ink, Pixel tip, Point2D direction, int pixelSize,
                                   double length, double halfWidth) {
        Point2D normal = new Point2D(-direction.getY(), direction.getX());
        int radius = (int) Math.ceil(Math.hypot(length, halfWidth) / pixelSize);
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                var offset = new Point2D(dx * pixelSize, dy * pixelSize);
                double depth = -offset.dotProduct(direction);
                if (depth >= 0 && depth <= length
                        && Math.abs(offset.dotProduct(normal)) <= pixelSize * 0.34 + depth * halfWidth / length) {
                    ink.add(new Pixel(tip.x() + dx, tip.y() + dy));
                }
            }
        }
    }

    private static void paintPixels(GraphicsContext graphics, Set<Pixel> ink, int size, Color color, int outline) {
        graphics.setFill(color);
        graphics.beginPath();
        for (Pixel pixel : ink) {
            graphics.rect(pixel.x() * size - outline, pixel.y() * size - outline, size + 2 * outline,
                    size + 2 * outline);
        }
        graphics.fill();
    }

    record Pixel(int x, int y) {
        static Pixel at(Point2D point, int size) {
            return new Pixel((int) Math.floor(point.getX() / size), (int) Math.floor(point.getY() / size));
        }

        Point2D center(int size) {
            return new Point2D((x + 0.5) * size, (y + 0.5) * size);
        }
    }

    record Arrow(Square from, Square to) {
        Square bend() {
            int files = Math.abs(to.file() - from.file());
            int ranks = Math.abs(to.rank() - from.rank());
            if (files * ranks != 2) {
                return null;
            }
            return files > ranks ? new Square(to.file(), from.rank()) : new Square(from.file(), to.rank());
        }
    }
}
