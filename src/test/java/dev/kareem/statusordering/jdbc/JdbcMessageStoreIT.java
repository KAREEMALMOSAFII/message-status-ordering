package dev.kareem.statusordering.jdbc;

import dev.kareem.statusordering.MessageStore;
import dev.kareem.statusordering.MessageStoreContract;
import org.junit.jupiter.api.BeforeAll;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class JdbcMessageStoreIT extends MessageStoreContract {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static JdbcMessageStore store;

    @BeforeAll
    static void init() {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setURL(POSTGRES.getJdbcUrl());
        ds.setUser(POSTGRES.getUsername());
        ds.setPassword(POSTGRES.getPassword());
        store = new JdbcMessageStore(ds);
        store.createSchema();
    }

    @Override
    protected MessageStore store() {
        return store;
    }
}
