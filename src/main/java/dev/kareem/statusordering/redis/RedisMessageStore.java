package dev.kareem.statusordering.redis;

import dev.kareem.statusordering.MessageRecord;
import dev.kareem.statusordering.MessageStatus;
import dev.kareem.statusordering.MessageStore;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import redis.clients.jedis.JedisPooled;

/**
 * Redis implementation of {@link MessageStore}. A message is a hash with
 * {@code status} and {@code version}; the compare-and-set runs as one Lua
 * script, which Redis executes atomically.
 */
public class RedisMessageStore implements MessageStore {

    private static final String CAS_SCRIPT = """
            local current = redis.call('HGET', KEYS[1], 'version')
            if current == false then current = '-1' end
            if current ~= ARGV[1] then return 0 end
            redis.call('HSET', KEYS[1], 'status', ARGV[2], 'version', ARGV[3])
            return 1""";

    private final JedisPooled redis;
    private final String keyPrefix;

    public RedisMessageStore(JedisPooled redis, String keyPrefix) {
        this.redis = redis;
        this.keyPrefix = keyPrefix;
    }

    private String key(String messageId) {
        return keyPrefix + messageId;
    }

    @Override
    public Optional<MessageRecord> find(String messageId) {
        Map<String, String> hash = redis.hgetAll(key(messageId));
        if (hash.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new MessageRecord(
                messageId, MessageStatus.valueOf(hash.get("status")), Long.parseLong(hash.get("version"))));
    }

    @Override
    public boolean compareAndSet(String messageId, long expectedVersion, MessageRecord next) {
        Object result = redis.eval(
                CAS_SCRIPT,
                List.of(key(messageId)),
                List.of(Long.toString(expectedVersion), next.status().name(), Long.toString(next.version())));
        return Long.valueOf(1).equals(result);
    }
}
