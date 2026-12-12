package dev.kareem.statusordering;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link MessageStore}, used by the tests and as a reference. */
public class InMemoryMessageStore implements MessageStore {

    private final ConcurrentHashMap<String, MessageRecord> records = new ConcurrentHashMap<>();

    @Override
    public Optional<MessageRecord> find(String messageId) {
        return Optional.ofNullable(records.get(messageId));
    }

    @Override
    public boolean compareAndSet(String messageId, long expectedVersion, MessageRecord next) {
        if (expectedVersion < 0) {
            return records.putIfAbsent(messageId, next) == null;
        }
        MessageRecord current = records.get(messageId);
        return current != null
                && current.version() == expectedVersion
                && records.replace(messageId, current, next);
    }
}
