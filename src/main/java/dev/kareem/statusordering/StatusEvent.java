package dev.kareem.statusordering;

/** One status callback as received from the provider. */
public record StatusEvent(String messageId, MessageStatus status) {
}
