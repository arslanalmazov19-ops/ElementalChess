package com.elementalchess.app.session;

import com.elementalchess.engine.api.AbilityStatus;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameEngine.MoveOption;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.api.MoveResult;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.Action;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Position.Square;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class GameSession {
    private final GameEngine engine = new GameEngine();
    private GameState state = engine.newGame();
    private List<MoveOption> legalMoves = engine.legalActions(state);
    private List<Move> prospectiveDrawMoves = List.of();
    private Square selected;
    private List<AbilityAction> pendingCasts = List.of();
    private Optional<Square> firstLanding = Optional.empty();
    private boolean inputLocked;

    public GameState state() {
        return state;
    }

    public Square selected() {
        return selected;
    }

    public List<MoveOption> selectedMoves() {
        if (selected == null || casting()) {
            return List.of();
        }
        return legalMoves.stream().filter(option -> option.move().from().equals(selected)).toList();
    }

    public void select(Square square) {
        if (!canInteract() || casting()) {
            return;
        }
        if (square.equals(selected)) {
            selected = null;
        } else if (canSelect(square)) {
            selected = square;
        }
    }

    public boolean selectForDrag(Square square) {
        if (casting() || !canSelect(square)) {
            return false;
        }
        selected = square;
        return true;
    }

    private boolean canSelect(Square square) {
        return canInteract() && state.position().pieceAt(square)
                .filter(piece -> piece.color() == state.position().activeColor()).isPresent();
    }

    public boolean canInteract() {
        return !inputLocked && state.outcome() == Outcome.ONGOING;
    }

    public Optional<AbilityStatus> abilityStatus() {
        if (selected == null || state.mode() != GameMode.MAGIC) {
            return Optional.empty();
        }
        return state.readyPosition().pieceIdAt(selected).flatMap(id -> engine.inspectAbility(state, id));
    }

    public boolean beginAbility() {
        if (!canInteract() || casting() || selected == null) {
            return false;
        }
        pendingCasts = state.readyPosition().pieceIdAt(selected)
                .map(id -> engine.legalAbilityActions(state, id)).orElse(List.of());
        return casting();
    }

    public boolean cancelAbility() {
        boolean wasCasting = casting();
        pendingCasts = List.of();
        firstLanding = Optional.empty();
        return wasCasting;
    }

    public boolean casting() {
        return !pendingCasts.isEmpty();
    }

    public Ability targetingAbility() {
        return casting() ? pendingCasts.getFirst().ability() : null;
    }

    public Optional<Square> firstLanding() {
        return firstLanding;
    }

    public boolean choosingFirstLanding() {
        return firstLanding.isEmpty() && pendingCasts.stream().anyMatch(action -> prefix(action).isPresent());
    }

    public Set<Square> abilityTargets() {
        if (choosingFirstLanding()) {
            return pendingCasts.stream().map(action -> prefix(action).orElseGet(action::finalSelection))
                    .collect(Collectors.toUnmodifiableSet());
        }
        return pendingCasts.stream().filter(action -> prefix(action).equals(firstLanding) && !stay(action))
                .map(AbilityAction::finalSelection).collect(Collectors.toUnmodifiableSet());
    }

    private Optional<Square> prefix(AbilityAction action) {
        return engine.abilitySelectionPrefix(state, action);
    }

    private boolean stay(AbilityAction action) {
        return switch (action.ability()) {
            case SELF_THAW -> action.target().equals(selected);
            case ICE_FREEZE -> firstLanding.isPresent() && action.followUp().isEmpty();
            default -> false;
        };
    }

    public Optional<AbilityAction> stayAction() {
        return pendingCasts.stream().filter(action -> prefix(action).equals(firstLanding) && stay(action)).findFirst();
    }

    public List<AbilityAction> chooseAbilityTarget(Square square) {
        if (!canInteract() || !casting()) {
            return List.of();
        }
        if (choosingFirstLanding() && pendingCasts.stream().anyMatch(action -> prefix(action).filter(square::equals).isPresent())) {
            firstLanding = Optional.of(square);
            return List.of();
        }
        return pendingCasts.stream().filter(action -> prefix(action).equals(firstLanding) && !stay(action)
                && action.finalSelection().equals(square)).toList();
    }

    public MoveResult submit(Action action) {
        if (inputLocked) {
            return new MoveResult(state, MoveResult.Status.ILLEGAL_MOVE);
        }
        MoveResult result = engine.submit(state, action);
        if (result.accepted()) {
            publish(result.state());
        }
        return result;
    }

    public MoveResult submitAnimated(Action action) {
        MoveResult result = submit(action);
        if (result.accepted()) {
            inputLocked = true;
        }
        return result;
    }

    public void animationFinished() {
        inputLocked = false;
    }

    public boolean animationInProgress() {
        return inputLocked;
    }

    public void resign() {
        if (canInteract()) {
            publish(engine.resign(state));
        }
    }

    public boolean canClaimCurrentDraw() {
        return canInteract() && engine.canClaimDraw(state);
    }

    public boolean canOfferDraw() {
        return canInteract() && engine.canOfferDraw(state, state.position().activeColor());
    }

    public boolean canAnswerDraw() {
        return canInteract() && engine.canAnswerDraw(state, state.position().activeColor());
    }

    public void offerDraw() {
        if (canOfferDraw()) {
            state = engine.offerDraw(state, state.position().activeColor());
        }
    }

    public void answerDraw(boolean accept) {
        if (canAnswerDraw()) {
            var answered = engine.answerDraw(state, state.position().activeColor(), accept);
            if (answered.outcome() == Outcome.MUTUAL_AGREEMENT) {
                publish(answered);
            } else {
                state = answered;
            }
        }
    }

    public List<Move> prospectiveDrawMoves() {
        return canInteract() ? prospectiveDrawMoves : List.of();
    }

    public boolean claimDraw(Optional<Move> intendedMove) {
        if (!canInteract()) {
            return false;
        }
        var claimed = intendedMove.map(move -> engine.claimDraw(state, move)).orElseGet(() -> engine.claimDraw(state));
        if (claimed == state) {
            return false;
        }
        publish(claimed);
        return true;
    }

    public void restart() {
        restart(state.mode());
    }

    public void restart(GameMode mode) {
        publish(engine.newGame(Objects.requireNonNull(mode)));
    }

    private void publish(GameState snapshot) {
        legalMoves = engine.legalActions(snapshot);
        prospectiveDrawMoves = engine.prospectiveDrawMoves(snapshot);
        state = snapshot;
        selected = null;
        cancelAbility();
        inputLocked = false;
    }
}
