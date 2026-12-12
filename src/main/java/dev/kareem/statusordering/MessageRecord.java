package dev.kareem.statusordering;

/** Immutable snapshot of a message. {@code version} is bumped on every accepted change. */
public record MessageRecord(String messageId, MessageStatus status, long version) {

    public MessageRecord advanceTo(MessageStatus next) {
        return new MessageRecord(messageId, next, version + 1);
    }
}
