package dev.kareem.statusordering.redis;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.kareem.statusordering.MessageStore;
import dev.kareem.statusordering.MessageStoreContract;
import org.junit.jupiter.api.BeforeAll;
import redis.clients.jedis.JedisPooled;

/**
 * Runs the store contract against a real Redis. Set {@code REDIS_HOST}
 * (and optionally {@code REDIS_PORT}); without it the test is skipped.
 */
class RedisMessageStoreIT extends MessageStoreContract {

    static RedisMessageStore store;

    @BeforeAll
    static void init() {
        String host = System.getenv("REDIS_HOST");
        assumeTrue(host != null, "REDIS_HOST not set, skipping Redis tests");
        int port = Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6379"));
        store = new RedisMessageStore(new JedisPooled(host, port), "msg:");
    }

    @Override
    protected MessageStore store() {
        return store;
    }
}
