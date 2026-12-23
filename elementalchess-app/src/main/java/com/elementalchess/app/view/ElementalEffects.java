package com.elementalchess.app.view;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Cell-relative pixel effects drawn on the existing board canvas. */
final class ElementalEffects {
    static final Color FROST = Color.web("#72D8F9");
    static final Color ICE_LIGHT = Color.web("#ECFAFF");
    static final Color ETHER = Color.web("#D6F5FF");
    static final Color GOLD = Color.web("#F9CF76");
    private static final Color FIRE = Color.web("#FF7C31");
    private static final Color FLAME = Color.web("#FFDB6B");
    private static final Color AIR = Color.web("#C8FBE6");

    private ElementalEffects() {
    }

    static double phase(double time, double start, double end) {
        return Math.clamp((time - start) / (end - start), 0, 1);
    }

    static void flame(GraphicsContext g, Point2D center, int size, double heat) {
        if (heat <= 0) return;
        int px = Math.max(1, size / 24);
        for (int column = -4; column <= 4; column++) {
            int height = (int) Math.ceil((2 + (4 - Math.abs(column)) * 0.9 + (column % 3 == 0 ? 2 : 0)) * heat);
            for (int row = 0; row < height; row++) {
                pixel(g, center.add(column * px, -row * px), px, row < height / 2 ? FLAME : FIRE);
            }
        }
    }

    static void fireTrail(GraphicsContext g, Point2D center, Point2D direction, int size, double time) {
        int px = Math.max(1, size / 22);
        var across = new Point2D(-direction.getY(), direction.getX());
        double weight = Math.min(phase(time, 0.16, 0.31), 1 - phase(time, 0.74, 1));
        g.save();
        g.setGlobalAlpha(weight);
        for (int step = 1; step <= 12; step++) {
            var core = center.subtract(direction.multiply((step + 1) * px));
            int radius = Math.max(0, 4 - step / 3);
            for (int offset = -radius; offset <= radius; offset++) {
                if (Math.abs(offset) == radius && (step + offset) % 3 == 0) continue;
                pixel(g, core.add(across.multiply(offset * px)), px,
                        step < 9 && Math.abs(offset) < radius ? FLAME : FIRE);
            }
        }
        g.restore();
    }

    static void fragments(GraphicsContext g, Point2D center, int size, Color color, double progress, boolean rising) {
        if (progress < 0 || progress >= 1) return;
        int px = Math.max(1, size / 23);
        g.save();
        g.setGlobalAlpha((1 - progress) * 0.88);
        for (int index = 0; index < 12; index++) {
            double angle = index * Math.PI / 6;
            double radius = size * (0.13 + progress * (0.16 + index % 3 * 0.05));
            double rise = rising ? progress * size * 0.24 : -progress * progress * size * 0.09;
            var point = center.add(Math.cos(angle) * radius, Math.sin(angle) * radius - rise);
            pixel(g, point, px, index % 4 == 0 ? ICE_LIGHT : color);
            if (index % 3 == 0) pixel(g, point.add(px, -px), px, color);
        }
        g.restore();
    }

    static void projectile(GraphicsContext g, Point2D from, Point2D contact, int size, double progress) {
        if (progress >= 1) return;
        int px = Math.max(1, size / 19);
        Point2D path = contact.subtract(from);
        for (int i = 5; i >= 0; i--) {
            var point = from.add(path.multiply(Math.max(0, progress - i * 0.036)));
            pixel(g, point, i < 2 ? px * 2 : px, i == 0 ? ICE_LIGHT : FROST);
        }
        pixel(g, from.add(path.multiply(progress)).add(px, -px), px, ICE_LIGHT);
    }

    static void iceCrystals(GraphicsContext g, double x, double y, int size) {
        int px = Math.max(1, size / 23);
        for (int flank : new int[]{-1, 1}) {
            Point2D base = new Point2D(x + size * (0.5 + flank * 0.30), y + size * 0.80);
            for (int row = 0; row < 5; row++) {
                var tip = base.add(flank * (row / 2) * px, -row * px);
                pixel(g, tip, px, ICE_LIGHT);
                if (row < 4) pixel(g, tip.add(-flank * px, 0), px, FROST);
                if (row < 2) pixel(g, tip.add(-flank * 2 * px, 0), px, FROST);
            }
        }
    }

    static void cracks(GraphicsContext g, Point2D center, int size, double opacity) {
        g.save();
        g.setGlobalAlpha(opacity);
        int px = Math.max(1, size / 24);
        for (int i = -5; i <= 5; i++) {
            var point = center.add(i * px + (i % 3) * px, -i * px);
            pixel(g, point, px, ICE_LIGHT);
            if (i > 0 && i < 4) pixel(g, point.add(-3 * px, -2 * px), px, FROST);
        }
        g.restore();
    }

    static void wind(GraphicsContext g, Point2D center, int size, double phase, double strength) {
        if (phase < 0 || phase >= 1) return;
        int px = Math.max(1, size / 28);
        g.save();
        g.setGlobalAlpha((1 - phase) * strength);
        for (int band = 0; band < 2; band++) {
            double radius = size * (0.14 + phase * 0.23 + band * 0.07);
            for (int index = 0; index < 30; index++) {
                if (index % 10 >= 7) continue;
                double angle = (index / 30.0 + phase * 0.42 + band * 0.17) * Math.TAU;
                pixel(g, center.add(Math.cos(angle) * radius, Math.sin(angle) * radius * 0.52), px * 2, AIR);
            }
        }
        g.restore();
    }

    static void lightning(GraphicsContext g, Point2D center, int size, double intensity, Color tint) {
        if (intensity <= 0) return;
        g.save();
        g.setGlobalAlpha(Math.min(1, intensity) * 0.74);
        g.setStroke(tint);
        g.setLineWidth(Math.max(1, size * 0.025));
        for (int side = -1; side <= 1; side += 2) {
            double x = center.getX() + size * side * 0.21;
            double y = center.getY() - size * 0.39;
            for (int segment = 0; segment < 5; segment++) {
                double nextX = x + size * side * (segment % 2 == 0 ? 0.09 : -0.14);
                double nextY = y + size * 0.15;
                g.strokeLine(x, y, nextX, nextY);
                x = nextX;
                y = nextY;
            }
        }
        g.restore();
    }

    static void spellbook(GraphicsContext g, Point2D center, int size, double time) {
        int px = Math.max(1, size / 23);
        int spread = 1 + (int) Math.round(4 * phase(time, 0, 0.23));
        g.save();
        g.setGlobalAlpha(Math.min(phase(time, 0, 0.10), 1 - phase(time, 0.70, 1)));
        for (int column = -spread; column <= spread; column++) {
            int rise = Math.abs(column) / 3;
            for (int row = -2; row <= 2; row++) {
                var point = center.add(column * px, (row - rise) * px);
                Color color = row == 2 || Math.abs(column) == spread ? Color.web("#926431")
                        : column == 0 || row == 0 ? GOLD : Color.web("#FFF2C0");
                pixel(g, point, px, color);
            }
        }
        g.restore();
        fragments(g, center, size / 2, GOLD, (time - 0.16) / 0.73, true);
    }

    private static void pixel(GraphicsContext g, Point2D point, int size, Color color) {
        g.setFill(color);
        g.fillRect(Math.rint(point.getX()), Math.rint(point.getY()), size, size);
    }
}
