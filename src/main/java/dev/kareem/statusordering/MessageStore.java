package dev.kareem.statusordering;

import java.util.Optional;

/**
 * Storage abstraction. The only write primitive is a compare-and-set on the
 * record version, which is what a relational table ({@code UPDATE ... WHERE
 * id = ? AND version = ?}) or a Redis script gives you.
 */
public interface MessageStore {

    Optional<MessageRecord> find(String messageId);

    /**
     * Replaces the stored record with {@code next} only if the stored version
     * still equals {@code expectedVersion}. A missing record is treated as
     * version {@code -1}, so the first write passes {@code -1}.
     *
     * @return true when the write was applied
     */
    boolean compareAndSet(String messageId, long expectedVersion, MessageRecord next);
}
