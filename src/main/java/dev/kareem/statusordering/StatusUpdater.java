package dev.kareem.statusordering;

import java.util.Optional;

/**
 * Applies status callbacks that may arrive late, twice or out of order.
 *
 * <p>Each event is handled as read, decide, compare-and-set. If another
 * callback for the same message wins the race, the loop re-reads and decides
 * again, so a stale event can never overwrite a newer state.
 */
public class StatusUpdater {

    public enum Result {
        /** The event moved the message forward. */
        APPLIED,
        /** The message already has this status (provider retry). */
        DUPLICATE,
        /** The message is already further along; the event is late. */
        STALE
    }

    private static final int MAX_ATTEMPTS = 20;

    private final MessageStore store;

    public StatusUpdater(MessageStore store) {
        this.store = store;
    }

    public Result apply(StatusEvent event) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            Optional<MessageRecord> existing = store.find(event.messageId());

            if (existing.isEmpty()) {
                MessageRecord first = new MessageRecord(event.messageId(), event.status(), 0);
                if (store.compareAndSet(event.messageId(), -1, first)) {
                    return Result.APPLIED;
                }
                continue;
            }

            MessageRecord current = existing.get();
            if (current.status() == event.status()) {
                return Result.DUPLICATE;
            }
            if (!event.status().supersedes(current.status())) {
                return Result.STALE;
            }
            if (store.compareAndSet(event.messageId(), current.version(), current.advanceTo(event.status()))) {
                return Result.APPLIED;
            }
        }
        throw new IllegalStateException(
                "Could not apply status for " + event.messageId() + " after " + MAX_ATTEMPTS + " attempts");
    }
}
