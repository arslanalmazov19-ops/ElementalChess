package com.elementalchess.engine.api;

import com.elementalchess.engine.model.Piece.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Draw negotiation is independent of chess position and repetition identity. */
public final class DrawOffers {
    public static final int LIMIT = 2;
    static final DrawOffers INITIAL = new DrawOffers(LIMIT, LIMIT, Optional.empty(), List.of());

    private final int whiteRemaining;
    private final int blackRemaining;
    private final Optional<Color> pending;
    private final List<Event> events;

    private DrawOffers(int whiteRemaining, int blackRemaining, Optional<Color> pending, List<Event> events) {
        this.whiteRemaining = whiteRemaining;
        this.blackRemaining = blackRemaining;
        this.pending = pending;
        this.events = List.copyOf(events);
    }

    public int remaining(Color side) {
        return side == Color.WHITE ? whiteRemaining : blackRemaining;
    }

    public Optional<Color> pending() {
        return pending;
    }

    public List<Event> events() {
        return events;
    }

    DrawOffers offer(Color side) {
        int white = side == Color.BLACK && whiteRemaining == 0 ? LIMIT : whiteRemaining;
        int black = side == Color.WHITE && blackRemaining == 0 ? LIMIT : blackRemaining;
        return new DrawOffers(white, black, Optional.of(side), append(new Event(Kind.OFFERED, side)));
    }

    DrawOffers resolve(Kind kind) {
        Color sender = pending.orElseThrow();
        boolean spent = kind == Kind.DECLINED || kind == Kind.DECLINED_BY_MOVE;
        return new DrawOffers(whiteRemaining - (spent && sender == Color.WHITE ? 1 : 0),
                blackRemaining - (spent && sender == Color.BLACK ? 1 : 0), Optional.empty(),
                append(new Event(kind, sender)));
    }

    DrawOffers clearPending() {
        return pending.isEmpty() ? this : new DrawOffers(whiteRemaining, blackRemaining, Optional.empty(), events);
    }

    private List<Event> append(Event event) {
        var next = new ArrayList<>(events);
        next.add(event);
        return next;
    }

    public record Event(Kind kind, Color sender) {
    }

    public enum Kind { OFFERED, DECLINED, DECLINED_BY_MOVE, ACCEPTED }
}
