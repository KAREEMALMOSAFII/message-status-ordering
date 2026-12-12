package dev.kareem.statusordering;

import static dev.kareem.statusordering.MessageStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.kareem.statusordering.StatusUpdater.Result;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StatusUpdaterTest {

    private InMemoryMessageStore store;
    private StatusUpdater updater;

    @BeforeEach
    void setUp() {
        store = new InMemoryMessageStore();
        updater = new StatusUpdater(store);
    }

    private MessageStatus statusOf(String id) {
        return store.find(id).orElseThrow().status();
    }

    @Test
    void inOrderEventsAreAllApplied() {
        for (MessageStatus s : List.of(QUEUED, SENDING, SENT, DELIVERED, READ)) {
            assertEquals(Result.APPLIED, updater.apply(new StatusEvent("m1", s)));
        }
        assertEquals(READ, statusOf("m1"));
        assertEquals(4, store.find("m1").orElseThrow().version());
    }

    @Test
    void lateEventDoesNotMoveStatusBackwards() {
        updater.apply(new StatusEvent("m1", DELIVERED));
        assertEquals(Result.STALE, updater.apply(new StatusEvent("m1", SENT)));
        assertEquals(DELIVERED, statusOf("m1"));
    }

    @Test
    void duplicateCallbackIsRecognised() {
        updater.apply(new StatusEvent("m1", SENT));
        assertEquals(Result.DUPLICATE, updater.apply(new StatusEvent("m1", SENT)));
        assertEquals(0, store.find("m1").orElseThrow().version());
    }

    @Test
    void failureCannotOverwriteDeliveryAndViceVersa() {
        updater.apply(new StatusEvent("a", DELIVERED));
        assertEquals(Result.STALE, updater.apply(new StatusEvent("a", FAILED)));
        assertEquals(DELIVERED, statusOf("a"));

        updater.apply(new StatusEvent("b", FAILED));
        assertEquals(Result.STALE, updater.apply(new StatusEvent("b", DELIVERED)));
        assertEquals(FAILED, statusOf("b"));
    }

    @Test
    void deliveredCanStillBecomeRead() {
        updater.apply(new StatusEvent("m1", DELIVERED));
        assertEquals(Result.APPLIED, updater.apply(new StatusEvent("m1", READ)));
        assertEquals(READ, statusOf("m1"));
    }

    @Test
    void messagesAreIndependent() {
        updater.apply(new StatusEvent("a", READ));
        updater.apply(new StatusEvent("b", QUEUED));
        assertEquals(READ, statusOf("a"));
        assertEquals(QUEUED, statusOf("b"));
    }

    @Test
    void anyShuffleOfTheLifecycleEndsInTheFinalState() {
        List<MessageStatus> lifecycle = List.of(QUEUED, SENDING, SENT, DELIVERED, READ);
        Random random = new Random(42);
        for (int round = 0; round < 200; round++) {
            String id = "m" + round;
            List<MessageStatus> shuffled = new ArrayList<>(lifecycle);
            Collections.shuffle(shuffled, random);
            shuffled.forEach(s -> updater.apply(new StatusEvent(id, s)));
            assertEquals(READ, statusOf(id));
        }
    }

    @Test
    void concurrentCallbacksConvergeOnTheFinalState() throws Exception {
        List<MessageStatus> lifecycle = List.of(QUEUED, SENDING, SENT, DELIVERED, READ);
        int messages = 200;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<java.util.concurrent.Future<?>> futures = new ArrayList<>();

        for (int m = 0; m < messages; m++) {
            String id = "c" + m;
            for (MessageStatus s : lifecycle) {
                futures.add(pool.submit(() -> {
                    start.await();
                    updater.apply(new StatusEvent(id, s));
                    return null;
                }));
            }
        }
        start.countDown();
        for (var f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        for (int m = 0; m < messages; m++) {
            assertEquals(READ, statusOf("c" + m));
        }
    }
}
