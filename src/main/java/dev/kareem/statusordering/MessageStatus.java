package dev.kareem.statusordering;

/**
 * Delivery states of an outbound message, modelled on the statuses messaging
 * providers report through status callbacks.
 *
 * <p>Every state has a rank. A state can only replace another one of a lower
 * rank, so the status of a message never moves backwards, whatever order the
 * callbacks arrive in. {@code DELIVERED}, {@code READ}, {@code FAILED} and
 * {@code UNDELIVERED} are final outcomes; the two failure states share the
 * rank of {@code DELIVERED}, so neither can overwrite the other.
 */
public enum MessageStatus {
    QUEUED(0),
    SENDING(1),
    SENT(2),
    DELIVERED(3),
    UNDELIVERED(3),
    FAILED(3),
    READ(4);

    private final int rank;

    MessageStatus(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    /** True when moving from {@code current} to this status is a forward step. */
    public boolean supersedes(MessageStatus current) {
        return this.rank > current.rank;
    }
}
