package kr.local.giftloop;

import java.util.Set;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Flow.Mark.*;

/** One optional, bounded sticker selection between picking a gift and sending it. */
public final class StickerFlow {
    public enum Move { ADD, TAB, CHOOSE, CLOSE, WAIT, READY, STOP }

    private enum State { START, DRAWER_OPENING, TAB_SELECTED, CHOSEN, CLOSING, FINISHED }

    private State state = State.START;
    private boolean attached;

    public StickerFlow() {}

    public boolean attached() { return attached; }

    /**
     * Feed stable, current marks only. A slot of -1 means verified empty stock.
     * Unknown slots wait for the caller's timeout. READY authorizes one send.
     */
    public Move step(Set<Mark> seen, int slot) {
        if (state == State.FINISHED) return Move.STOP;
        boolean add = seen.contains(STICKER), applied = seen.contains(APPLIED);
        if (seen.contains(LIMIT) || (add && applied)) {
            state = State.FINISHED;
            return Move.STOP;
        }
        if (seen.contains(OPEN) || seen.contains(BAG) || seen.contains(GIFT)
                || seen.contains(LIST) || seen.contains(BY_NAME) || seen.contains(BY_LEVEL)
                || seen.contains(BY_AVAILABLE)) return Move.WAIT;

        boolean drawer = seen.contains(DRAWER), category = seen.contains(CATEGORY);
        boolean pokemon = seen.contains(POKEMON);
        boolean confirmation = seen.contains(SEND) && !drawer && !category && !pokemon;
        switch (state) {
            case START:
                if (!confirmation || !add) return Move.WAIT;
                state = State.DRAWER_OPENING;
                return Move.ADD;
            case DRAWER_OPENING:
            case TAB_SELECTED:
                if (!drawer || !category || applied) return Move.WAIT;
                if (!pokemon) {
                    if (state == State.TAB_SELECTED) return Move.WAIT;
                    state = State.TAB_SELECTED;
                    return Move.TAB;
                }
                state = State.TAB_SELECTED;
                if (slot == -1) {
                    state = State.CLOSING;
                    return Move.CLOSE;
                }
                if (slot < 0 || slot > 7) return Move.WAIT;
                state = State.CHOSEN;
                return Move.CHOOSE;
            case CHOSEN:
            case CLOSING:
                if (!confirmation || !(state == State.CHOSEN ? applied : add)) return Move.WAIT;
                attached = state == State.CHOSEN;
                state = State.FINISHED;
                return Move.READY;
            default:
                return Move.STOP;
        }
    }
}
