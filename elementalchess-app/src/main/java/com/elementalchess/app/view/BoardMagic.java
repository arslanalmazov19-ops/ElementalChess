package com.elementalchess.app.view;

import com.elementalchess.app.Language;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.Effect;
import com.elementalchess.engine.model.Effect.Kind;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Position.Square;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

record BoardMagic(Set<Square> walls, Map<Square, Mark> pieces) {
    static final BoardMagic EMPTY = new BoardMagic(Set.of(), Map.of());

    static BoardMagic from(GameState state) {
        if (state.mode() != GameMode.MAGIC) {
            return EMPTY;
        }
        var ready = state.readyPosition();
        var magic = ready.magic();
        var pieces = new HashMap<Square, Mark>();
        ready.pieceIds().forEach((square, id) -> {
            var effects = new EnumMap<Kind, Integer>(Kind.class);
            for (var effect : magic.effects()) {
                if (effect.target() instanceof Effect.PieceTarget target && target.id().equals(id)) {
                    effects.put(effect.kind(), effect.remainingOpponentTurns(ready.halfTurn(), ready.board().activeColor()));
                }
            }
            int cooldown = state.cooldown(id);
            if (cooldown > 0 || !effects.isEmpty()) {
                pieces.put(square, new Mark(Map.copyOf(effects), cooldown));
            }
        });
        return new BoardMagic(magic.walls(), Map.copyOf(pieces));
    }

    static List<Expired> expired(GameState before, GameState after) {
        if (before.mode() != GameMode.MAGIC) {
            return List.of();
        }
        var next = after.readyPosition();
        var expired = new ArrayList<Expired>();
        for (var effect : before.readyPosition().magic().effects()) {
            if (next.magic().effects().contains(effect)) {
                continue;
            }
            switch (effect.target()) {
                case Effect.CellTarget cell -> expired.add(new Expired(effect.kind(), cell.square()));
                case Effect.PieceTarget piece -> {
                    if (next.squareOf(piece.id()).isPresent()) {
                        before.readyPosition().squareOf(piece.id())
                                .ifPresent(square -> expired.add(new Expired(effect.kind(), square)));
                    }
                }
            }
        }
        return List.copyOf(expired);
    }

    String accessibleDescription() {
        return accessibleDescription(Language.RU);
    }

    String accessibleDescription(Language language) {
        var text = new ArrayList<String>();
        walls.stream().map(Square::notation).sorted().forEach(square -> text.add(square + language.text(" — стена", " — wall")));
        pieces.entrySet().stream().sorted(java.util.Comparator.comparing(entry -> entry.getKey().notation()))
                .forEach(entry -> {
                    String square = entry.getKey().notation();
                    Mark mark = entry.getValue();
                    if (mark.effects().contains(Kind.FREEZE)) text.add(square + language.text(" — заморозка: ", " — freeze: ") + mark.durations().get(Kind.FREEZE));
                    if (mark.effects().contains(Kind.SHIELD)) text.add(square + language.text(" — щит: ", " — shield: ") + mark.durations().get(Kind.SHIELD));
                    if (mark.effects().contains(Kind.STUN)) text.add(square + language.text(" — оглушение: ", " — stun: ") + mark.durations().get(Kind.STUN));
                    if (mark.cooldown() > 0) text.add(square + language.text(" — перезарядка ", " — cooldown ") + mark.cooldown());
                });
        return String.join(". ", text);
    }

    static void wall(GraphicsContext g, int x, int y, int size, double fraction) {
        int brick = Math.max(3, size / 7);
        int left = x + (size - 5 * brick) / 2;
        int top = y + (size - 3 * brick) / 2;
        g.save();
        g.beginPath();
        g.rect(x, top + 3 * brick * (1 - fraction), size, 3 * brick * fraction + 2);
        g.clip();
        g.setFill(Color.web("#342E2B"));
        g.fillRect(left - 1, top - 1, 5 * brick + 2, 3 * brick + 2);
        var stone = MagicVisuals.color(Ability.PIERCING_STRIKE);
        for (int row = 0; row < 3; row++) {
            int offset = row % 2;
            for (int column = 0; column < 5; column++) {
                int cell = left + column * brick;
                int layer = top + row * brick;
                g.setFill((column + offset) % 2 == 0 ? stone : stone.darker());
                g.fillRect(cell, layer, brick, brick - 1);
                if ((column + offset) % 2 == 0) {
                    g.setFill(stone.brighter());
                    g.fillRect(cell, layer, brick, 1);
                    g.setFill(Color.web("#493A32"));
                    g.fillRect(cell, layer + 1, 1, brick - 2);
                }
            }
        }
        g.restore();
    }

    static void effect(GraphicsContext g, Kind kind, int x, int y, int size, double opacity) {
        g.save();
        g.setGlobalAlpha(opacity);
        int unit = Math.max(2, size / 18);
        switch (kind) {
            case STONE_WALL -> wall(g, x, y, size, 1);
            case FREEZE -> {
                var ice = MagicVisuals.color(Ability.ICE_FREEZE);
                g.setFill(ice.deriveColor(0, 1, 1, 0.20));
                g.fillRect(x + 4 * unit, y + 4 * unit, size - 8 * unit, size - 8 * unit);
                ElementalEffects.iceCrystals(g, x, y, size);
            }
            case SHIELD -> {
                g.setStroke(MagicVisuals.color(Ability.ROYAL_SHIELD).deriveColor(0, 1, 1, 0.56));
                g.setLineWidth(1);
                g.strokePolygon(new double[]{x + size / 2.0, x + size - 3, x + size - 5, x + size / 2.0, x + 5, x + 3},
                        new double[]{y + 3, y + 9, y + size - 12, y + size - 3, y + size - 12, y + 9}, 6);
                g.setFill(MagicVisuals.color(Ability.ROYAL_SHIELD));
                int edge = 2 * unit;
                for (int horizontal : new int[]{x + edge, x + size - edge - unit}) {
                    for (int vertical : new int[]{y + edge, y + size - edge - unit}) {
                        g.fillRect(horizontal, vertical, unit, unit);
                        g.fillRect(horizontal == x + edge ? horizontal + unit : horizontal - unit,
                                vertical, unit, unit);
                        g.fillRect(horizontal, vertical == y + edge ? vertical + unit : vertical - unit, unit, unit);
                    }
                }
            }
            case STUN -> {
                g.setFill(Color.web("#23262D"));
                g.fillRect(x + 2, y + 2, 5 * unit, 4 * unit);
                g.setFill(Color.web("#FFCF79"));
                g.fillRect(x + 2 + 2 * unit, y + 2, unit, unit);
                g.fillRect(x + 2 + unit, y + 2 + unit, 3 * unit, unit);
                g.fillRect(x + 2 + 2 * unit, y + 2 + 2 * unit, unit, unit);
                g.fillRect(x + 2 + 3 * unit, y + 2 + 3 * unit, unit, unit);
            }
        }
        g.restore();
    }

    static void cooldown(GraphicsContext g, int turns, int x, int y, int size) {
        int edge = Math.max(11, size / 4);
        g.save();
        g.setFill(Color.web("#23262D"));
        g.fillRect(x + size - edge - 2, y + 2, edge, edge);
        g.setFill(Color.web("#C3DDF1"));
        g.setFont(Font.font("Monospaced", edge - 1));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(Integer.toString(turns), x + size - edge / 2.0 - 2, y + 2 + edge / 2.0);
        g.restore();
    }

    static void burst(GraphicsContext g, Point2D center, int square, Color color, double progress) {
        if (progress < 0 || progress >= 1) {
            return;
        }
        g.save();
        g.setGlobalAlpha(1 - progress);
        g.setFill(color);
        int pixel = Math.max(2, square / 16);
        for (int i = 0; i < 9; i++) {
            double angle = i * Math.PI * 2 / 9;
            double distance = square * (0.16 + progress * (0.18 + 0.04 * (i % 3)));
            g.fillRect(Math.round(center.getX() + Math.cos(angle) * distance),
                    Math.round(center.getY() + Math.sin(angle) * distance), pixel, pixel);
        }
        g.restore();
    }

    static void wave(GraphicsContext g, Point2D center, int square, Color color, double progress) {
        if (progress < 0 || progress >= 1) {
            return;
        }
        int radius = Math.max(4, (int) (square * (0.14 + progress * 0.40)));
        g.save();
        g.setGlobalAlpha(1 - progress);
        g.setStroke(color);
        g.setLineWidth(2);
        double x = Math.rint(center.getX());
        double y = Math.rint(center.getY());
        g.strokePolygon(new double[]{x, x + radius, x, x - radius}, new double[]{y - radius, y, y + radius, y}, 4);
        g.restore();
    }

    static void duration(GraphicsContext g, Kind kind, int remaining, int x, int y, int size) {
        int badge = Math.max(8, size / 7);
        g.save();
        g.setFill(Color.web("#23262D"));
        g.fillRect(x, y, badge, badge);
        g.setFill(switch (kind) {
            case SHIELD -> ElementalEffects.GOLD;
            case FREEZE -> ElementalEffects.FROST;
            case STUN -> Color.web("#F2AB94");
            case STONE_WALL -> ElementalEffects.ETHER;
        });
        g.setFont(Font.font("Monospaced", badge - 1));
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText(Integer.toString(remaining), x + badge / 2.0, y + badge / 2.0);
        g.restore();
    }

    record Mark(Map<Kind, Integer> durations, int cooldown) {
        Set<Kind> effects() {
            return durations.keySet();
        }
    }

    record Expired(Kind kind, Square square) {
    }
}
