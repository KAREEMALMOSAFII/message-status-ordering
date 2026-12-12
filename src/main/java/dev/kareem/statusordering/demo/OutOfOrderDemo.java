package dev.kareem.statusordering.demo;

import dev.kareem.statusordering.InMemoryMessageStore;
import dev.kareem.statusordering.MessageStatus;
import dev.kareem.statusordering.StatusEvent;
import dev.kareem.statusordering.StatusUpdater;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Replays the same shuffled callbacks through a naive "last write wins"
 * handler and through {@link StatusUpdater}, and prints both outcomes.
 *
 * <pre>mvn -q compile exec:java -Dexec.mainClass=dev.kareem.statusordering.demo.OutOfOrderDemo</pre>
 */
public final class OutOfOrderDemo {

    private OutOfOrderDemo() {
    }

    public static void main(String[] args) {
        List<MessageStatus> arrival = List.of(
                MessageStatus.SENDING, MessageStatus.DELIVERED, MessageStatus.SENT, MessageStatus.READ,
                MessageStatus.DELIVERED);

        Map<String, MessageStatus> naive = new HashMap<>();
        InMemoryMessageStore store = new InMemoryMessageStore();
        StatusUpdater ordered = new StatusUpdater(store);

        System.out.printf("%-12s | %-14s | %s%n", "callback", "naive result", "ordered result");
        System.out.println("-".repeat(52));
        for (MessageStatus s : arrival) {
            naive.put("m1", s);
            var result = ordered.apply(new StatusEvent("m1", s));
            System.out.printf("%-12s | %-14s | %s%n", s, naive.get("m1"), result);
        }
        System.out.println("-".repeat(52));
        System.out.println("naive final status:   " + naive.get("m1"));
        System.out.println("ordered final status: " + store.find("m1").orElseThrow().status());
    }
}
