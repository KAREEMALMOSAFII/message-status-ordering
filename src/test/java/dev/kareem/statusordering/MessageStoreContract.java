package dev.kareem.statusordering;

import static dev.kareem.statusordering.MessageStatus.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Behaviour every {@link MessageStore} must have. Subclasses supply the store. */
public abstract class MessageStoreContract {

    protected abstract MessageStore store();

    private static String id() {
        return "m-" + UUID.randomUUID();
    }

    @Test
    void firstWriteSucceedsOnlyOnce() {
        String id = id();
        assertTrue(store().compareAndSet(id, -1, new MessageRecord(id, QUEUED, 0)));
        assertFalse(store().compareAndSet(id, -1, new MessageRecord(id, SENT, 0)));
        assertEquals(QUEUED, store().find(id).orElseThrow().status());
    }

    @Test
    void writeWithWrongVersionIsRejected() {
        String id = id();
        store().compareAndSet(id, -1, new MessageRecord(id, QUEUED, 0));
        assertFalse(store().compareAndSet(id, 5, new MessageRecord(id, SENT, 6)));
        assertTrue(store().compareAndSet(id, 0, new MessageRecord(id, SENT, 1)));
        assertEquals(1, store().find(id).orElseThrow().version());
    }

    @Test
    void unknownMessageIsEmpty() {
        assertTrue(store().find(id()).isEmpty());
    }

    @Test
    void concurrentCallbacksConvergeOnTheFinalState() throws Exception {
        StatusUpdater updater = new StatusUpdater(store());
        List<MessageStatus> lifecycle = List.of(QUEUED, SENDING, SENT, DELIVERED, READ);
        int messages = 25;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<String> ids = new ArrayList<>();
        List<Future<?>> futures = new ArrayList<>();
        for (int m = 0; m < messages; m++) {
            String id = id();
            ids.add(id);
            for (MessageStatus s : lifecycle) {
                futures.add(pool.submit(() -> {
                    start.await();
                    updater.apply(new StatusEvent(id, s));
                    return null;
                }));
            }
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);
        for (String id : ids) {
            assertEquals(READ, store().find(id).orElseThrow().status());
        }
    }
}
