package kr.local.giftloop;

import java.util.Set;

/**
 * Two passes over the game's own sorted list. Input must be a stable frame.
 * Each action is issued once. The caller must abort on gesture failure, lost
 * focus or timeout, and must not retry a tap on an unchanged screen.
 */
public final class Flow {
    public enum Mark {
        LIST, LOW, AZ, BY_LEVEL, BY_NAME, OPEN, PROFILE, ACTIVE, BAG, SEND,
        LIMIT, GIFT, FIRST, CLOSE, DISMISS, PICK, IDENTITY,
        BY_AVAILABLE, AVAILABLE, ACTIVE_ALT, PROFILE_ALT, HEADER,
        STICKER, DRAWER, CATEGORY, POKEMON, APPLIED,
        DAILY, FULL, CONTINUE_FULL, ACK, EMPTY
    }

    public enum Action {
        WAIT, SORT, BY_LEVEL, BY_NAME, FIRST, OPEN, GIFT, DISMISS, CLOSE,
        ACTIVE, PICK, SEND, NEXT, STOP, DONE, BY_AVAILABLE, ACK, CONTINUE_FULL
    }

    private enum State {
        LIST, MENU, ARRIVE, GIFT_PAGE, OPENING, DISMISSING, BAG, CONFIRM,
        SENDING, RETURN, STOPPED, FINISHED,
        FULL_PROMPT, CONTINUING, NOTICE, ACKED, NOTICE_DISMISSED
    }

    private final int visitLimit, openLimit, sendLimit;
    private final boolean availableFirst, daily, allStock, allowFull;
    private boolean opening;
    private boolean canFlagLastGift, lastGift;
    private int opened, sent, visited, sortAttempts, consecutiveInactive;
    private State state = State.LIST;
    private String message = "프렌드 목록 확인";
    private String notice = "";

    public Flow(int visitLimit, int openLimit, int sendLimit) {
        this(visitLimit, openLimit, sendLimit, false);
    }

    public Flow(int visitLimit, int openLimit, int sendLimit, boolean availableFirst) {
        this(visitLimit, openLimit, sendLimit, availableFirst, false, false, false);
    }

    /** Each unlimited pass ignores both numeric caps, including zero. */
    public Flow(int visitLimit, int openLimit, int sendLimit, boolean availableFirst,
                boolean daily, boolean allStock, boolean allowFull) {
        if (visitLimit < 0 || openLimit < 0 || sendLimit < 0) {
            throw new IllegalArgumentException("횟수는 0 이상이어야 합니다.");
        }
        this.visitLimit = visitLimit;
        this.openLimit = openLimit;
        this.sendLimit = sendLimit;
        this.availableFirst = availableFirst;
        this.daily = daily;
        this.allStock = allStock;
        this.allowFull = allowFull;
        opening = daily || (visitLimit > 0 && openLimit > 0);
        if (!opening && !canSend()) finish();
    }

    private boolean canSend() { return allStock || (visitLimit > 0 && sendLimit > 0); }

    public String status() { return message; }
    public String notice() { return notice; }
    public int opened() { return opened; }
    public int sent() { return sent; }
    /** Number of distinct profiles in the current pass. */
    public int visited() { return visited; }
    public boolean opening() { return opening; }

    /** Only fingerprint a friend if this and plainProfile(seen) are both true. */
    public boolean needsIdentity() {
        return state == State.ARRIVE || state == State.OPENING || state == State.CONTINUING
                || state == State.DISMISSING;
    }

    private boolean endingOnNotice() {
        return state == State.NOTICE || state == State.ACKED || state == State.NOTICE_DISMISSED;
    }

    public boolean maySeeNotice() {
        return needsIdentity() || endingOnNotice() || state == State.FULL_PROMPT
                || state == State.GIFT_PAGE || state == State.BAG || state == State.CONFIRM
                || state == State.SENDING;
    }

    /** The verified bag frame that just produced PICK contained a single gift. */
    public void lastGift() {
        if (!canFlagLastGift) throw new IllegalStateException("선물 선택 직후에만 설정할 수 있습니다.");
        canFlagLastGift = false;
        lastGift = true;
    }

    /** The opening pass has reached the last page of the sorted friend list. */
    public void finishScanning() {
        if (!opening || state != State.ARRIVE) throw new IllegalStateException("목록 스캔 중이 아닙니다.");
        closePass();
    }

    private static boolean menu(Set<Mark> seen) {
        return seen.contains(Mark.BY_LEVEL) || seen.contains(Mark.BY_NAME)
                || seen.contains(Mark.BY_AVAILABLE);
    }

    private String sortLabel() {
        return opening ? "낮은 우정도순" : availableFirst ? "보낼 수 있는 순" : "이름 오름차순";
    }

    private static boolean giftPage(Set<Mark> seen) {
        return seen.contains(Mark.OPEN) || seen.contains(Mark.GIFT)
                || seen.contains(Mark.BAG) || seen.contains(Mark.SEND);
    }

    public static boolean plainProfile(Set<Mark> seen) {
        return seen.contains(Mark.PROFILE) && !seen.contains(Mark.LIST)
                && !menu(seen) && !giftPage(seen) && !dialog(seen);
    }

    private static boolean dialog(Set<Mark> seen) {
        return seen.contains(Mark.LIMIT) || seen.contains(Mark.DAILY) || seen.contains(Mark.FULL)
                || seen.contains(Mark.ACK) || seen.contains(Mark.CONTINUE_FULL)
                || seen.contains(Mark.EMPTY);
    }

    /** Handle only verified notices. An isolated button cannot authorize a tap. */
    private Action handleDialog(Set<Mark> seen) {
        if (!opening && seen.contains(Mark.EMPTY)) {
            notice += (notice.isEmpty() ? "" : " · ") + "보낼 선물 소진";
            return finish();
        }
        if (!opening && seen.contains(Mark.LIMIT)) return stop("선물 한도 안내를 확인해 주세요");
        if (!opening || !maySeeNotice() || seen.contains(Mark.EMPTY)
                || seen.contains(Mark.BAG) || seen.contains(Mark.SEND) || menu(seen)) {
            return Action.WAIT;
        }
        boolean dailyLimit = seen.contains(Mark.DAILY) || seen.contains(Mark.LIMIT);
        boolean full = seen.contains(Mark.FULL);
        if (!dailyLimit && !full) return Action.WAIT;
        if (state == State.ACKED || state == State.NOTICE_DISMISSED) return Action.WAIT;

        // A daily limit takes precedence over any visible invitation to continue.
        if (!dailyLimit && allowFull && state != State.NOTICE) {
            if (state == State.CONTINUING) return Action.WAIT;
            if (!seen.contains(Mark.CONTINUE_FULL)) {
                return move(State.FULL_PROMPT, Action.WAIT, "가방 가득 참 · 계속 열기 확인");
            }
            notice = "가방 가득 참 · 계속 열기 선택";
            return move(State.CONTINUING, Action.CONTINUE_FULL, "열기 결과 확인");
        }
        if (state != State.NOTICE) {
            notice += (notice.isEmpty() ? "" : " · ")
                    + (dailyLimit ? "일일 열기 한도 도달" : "가방 가득 참 · 열기 종료");
        }
        if (seen.contains(Mark.ACK)) return move(State.ACKED, Action.ACK, "안내 닫기");
        return move(State.NOTICE, Action.WAIT, notice);
    }

    /**
     * repeatedProfile means the current identity was seen earlier in this
     * pass. Clear the caller's identity set whenever opening() changes.
     */
    public Action step(Set<Mark> seen, boolean repeatedProfile) {
        canFlagLastGift = false;
        if (state == State.STOPPED) return Action.STOP;
        if (state == State.FINISHED) return Action.DONE;
        if (dialog(seen)) return handleDialog(seen);
        boolean receivedGift = seen.contains(Mark.OPEN) || seen.contains(Mark.GIFT);
        boolean bag = seen.contains(Mark.BAG);
        boolean send = seen.contains(Mark.SEND);
        if ((bag && send) || (receivedGift && (bag || send))) {
            return stop("선물 화면을 구분할 수 없어요");
        }
        // After an opening limit, return to the list without crediting the attempt.
        // Some dialogs return directly to the list or profile without an OPEN page.
        if (endingOnNotice()) {
            if (menu(seen)) return Action.WAIT;
            if (plainProfile(seen)) return closePass();
            if (seen.contains(Mark.LIST) && !giftPage(seen) && !seen.contains(Mark.PROFILE)) {
                state = State.RETURN;
            } else if (seen.contains(Mark.OPEN) && !seen.contains(Mark.LIST)
                    && state != State.NOTICE_DISMISSED) {
                return move(State.NOTICE_DISMISSED, Action.DISMISS, "받은 선물 닫기");
            } else {
                return Action.WAIT;
            }
        }

        // The sort menu may be drawn on top of a still visible list.
        if (state == State.MENU) {
            if (giftPage(seen) || seen.contains(Mark.PROFILE)) return Action.WAIT;
            Mark choice = opening ? Mark.BY_LEVEL : availableFirst ? Mark.BY_AVAILABLE : Mark.BY_NAME;
            if (!seen.contains(choice)) return Action.WAIT;
            sortAttempts++;
            return move(State.LIST, Action.valueOf(choice.name()), sortLabel() + " 확인");
        }
        if (menu(seen)) return Action.WAIT;
        if (state == State.LIST || state == State.RETURN) {
            if (!seen.contains(Mark.LIST) || seen.contains(Mark.PROFILE) || giftPage(seen)) {
                return Action.WAIT;
            }
            if (state == State.RETURN) {
                if (!opening || !canSend()) return finish();
                opening = false;
                visited = 0;
                sortAttempts = 0;
                state = State.LIST;
            }
            boolean low = seen.contains(Mark.LOW), az = seen.contains(Mark.AZ);
            boolean available = seen.contains(Mark.AVAILABLE);
            if ((low && az) || (available && (low || az))) {
                return stop("두 정렬 표시가 겹쳐요");
            }
            if (opening ? low : availableFirst ? available : az) {
                return move(State.ARRIVE, Action.FIRST, "첫 프렌드 확인");
            }
            // Selecting the same sort twice reverses its direction. Never
            // assume the default direction or enter an unverified list.
            if (sortAttempts >= 2) {
                return stop(sortLabel() + " 확인 실패");
            }
            return move(State.MENU, Action.SORT, opening ? "우정도 정렬 찾기"
                    : availableFirst ? "보낼 수 있는 순 찾기" : "이름 정렬 찾기");
        }
        if (seen.contains(Mark.LIST)) return Action.WAIT;

        switch (state) {
            case ARRIVE:
            case GIFT_PAGE:
                if (seen.contains(Mark.OPEN)) {
                    return opening
                            ? move(State.OPENING, Action.OPEN, "열기 결과 확인")
                            : move(State.DISMISSING, Action.DISMISS, "받은 선물 닫기");
                }
                if (state == State.GIFT_PAGE) return Action.WAIT;
                if (seen.contains(Mark.GIFT)) {
                    return move(State.GIFT_PAGE, Action.GIFT, "받은 선물 확인");
                }
                break;
            case BAG:
                if (seen.contains(Mark.BAG)) {
                    canFlagLastGift = true;
                    return move(State.CONFIRM, Action.PICK, "보내기 버튼 확인");
                }
                return Action.WAIT;
            case CONFIRM:
                if (seen.contains(Mark.SEND)) {
                    return move(State.SENDING, Action.SEND, "보내기 결과 확인");
                }
                return Action.WAIT;
            case SENDING:
                if (!plainProfile(seen)) return Action.WAIT;
                sent++;
                if (lastGift) {
                    notice += (notice.isEmpty() ? "" : " · ") + "마지막 선물 보냄";
                    return closePass();
                }
                return advance();
            case OPENING:
            case CONTINUING:
            case DISMISSING:
                break;
            default:
                return Action.WAIT;
        }

        // Count only after a return to a normal profile. A lingering popup
        // or a profile visible through its background is not confirmation.
        if (!plainProfile(seen)) return Action.WAIT;
        if (state == State.OPENING || state == State.CONTINUING) opened++;
        if (repeatedProfile) return closePass();
        visited++;
        if (!opening && seen.contains(Mark.ACTIVE)) {
            consecutiveInactive = 0;
            return move(State.BAG, Action.ACTIVE, "선물 목록 확인");
        }
        if (!opening && availableFirst && !allStock && ++consecutiveInactive >= 2) return closePass();
        return advance();
    }

    private Action advance() {
        boolean unlimited = opening ? daily : allStock;
        if (!unlimited && (visited >= visitLimit || (opening ? opened >= openLimit : sent >= sendLimit))) {
            return closePass();
        }
        return move(State.ARRIVE, Action.NEXT, "다음 프렌드 확인");
    }

    private Action closePass() {
        return move(State.RETURN, Action.CLOSE, "프렌드 목록 복귀");
    }

    private Action finish() {
        return move(State.FINISHED, Action.DONE, "처리 완료");
    }

    private Action stop(String reason) {
        return move(State.STOPPED, Action.STOP, reason);
    }

    private Action move(State next, Action action, String status) {
        state = next;
        message = status;
        return action;
    }
}
