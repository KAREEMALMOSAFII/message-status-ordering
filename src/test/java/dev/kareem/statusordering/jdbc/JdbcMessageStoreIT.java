package dev.kareem.statusordering.jdbc;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.kareem.statusordering.MessageStore;
import dev.kareem.statusordering.MessageStoreContract;
import org.junit.jupiter.api.BeforeAll;
import org.postgresql.ds.PGSimpleDataSource;

/**
 * Runs the store contract against a real PostgreSQL. Set {@code POSTGRES_URL}
 * (for example {@code jdbc:postgresql://localhost:5432/test}), {@code POSTGRES_USER}
 * and {@code POSTGRES_PASSWORD}; without them the test is skipped. CI provides
 * a service container, locally: {@code docker compose up -d}.
 */
class JdbcMessageStoreIT extends MessageStoreContract {

    static JdbcMessageStore store;

    @BeforeAll
    static void init() {
        String url = System.getenv("POSTGRES_URL");
        assumeTrue(url != null, "POSTGRES_URL not set, skipping PostgreSQL tests");
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setURL(url);
        ds.setUser(System.getenv().getOrDefault("POSTGRES_USER", "postgres"));
        ds.setPassword(System.getenv().getOrDefault("POSTGRES_PASSWORD", "postgres"));
        store = new JdbcMessageStore(ds);
        store.createSchema();
    }

    @Override
    protected MessageStore store() {
        return store;
    }
}
