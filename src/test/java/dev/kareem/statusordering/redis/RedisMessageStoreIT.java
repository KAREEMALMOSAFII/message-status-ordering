package dev.kareem.statusordering.redis;

import dev.kareem.statusordering.MessageStore;
import dev.kareem.statusordering.MessageStoreContract;
import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import redis.clients.jedis.JedisPooled;

@Testcontainers
class RedisMessageStoreIT extends MessageStoreContract {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    static RedisMessageStore store;

    @BeforeAll
    static void init() {
        store = new RedisMessageStore(new JedisPooled(REDIS.getHost(), REDIS.getMappedPort(6379)), "msg:");
    }

    @Override
    protected MessageStore store() {
        return store;
    }
}
