# message-status-ordering

[![CI](https://github.com/KAREEMALMOSAFII/message-status-ordering/actions/workflows/ci.yml/badge.svg)](https://github.com/KAREEMALMOSAFII/message-status-ordering/actions/workflows/ci.yml) [![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A small, dependency-free Java library that solves one problem well: **delivery-status callbacks from a messaging provider (Twilio-style) arrive late, twice, or out of order, and the stored message status must still end up correct.**

It is a clean-room reduction of a problem I work on in production messaging systems. It contains no code or data from any employer.

## The problem

A provider reports a message's progress through separate HTTP callbacks: `queued`, `sending`, `sent`, `delivered`, `read`. Nothing guarantees they reach your server in that order, or once, or sequentially.

```mermaid
sequenceDiagram
    participant P as Provider
    participant A as Your service
    participant DB as Store
    P->>A: delivered
    A->>DB: status = delivered
    P->>A: sent (arrives late)
    Note over A,DB: Naive "last write wins" sets status = sent, which is wrong
    A--xDB: rejected, rank(sent) < rank(delivered)
```

Two things go wrong with "last write wins":

1. A late `sent` overwrites `delivered`, so the UI and any retry logic see the wrong state.
2. Two callbacks for the same message processed at the same time both read the old status and the slower write wins.

## The approach

1. **Monotonic state ranks.** Each status has a rank (`QUEUED 0 < SENDING 1 < SENT 2 < DELIVERED / FAILED / UNDELIVERED 3 < READ 4`). An event is applied only if its rank is higher than the stored one. A late event is classified as `STALE`; a repeat is `DUPLICATE`. Neither changes anything.
2. **Optimistic locking.** Every record carries a `version`. A write is a compare-and-set on that version. If a concurrent callback got there first, the loser re-reads, re-decides and retries, so a stale event cannot sneak in between the read and the write.
3. **A tiny storage seam.** `MessageStore` has exactly one write primitive, `compareAndSet(id, expectedVersion, next)`. In a database that is `UPDATE ... SET status = ?, version = version + 1 WHERE id = ? AND version = ?`; in Redis it is a Lua script or `WATCH/MULTI`. `InMemoryMessageStore` is the reference implementation used by the tests.

| Class | Responsibility |
|---|---|
| `MessageStatus` | Statuses and their ranks; `supersedes` decides whether a step is forward |
| `StatusUpdater` | Read, decide, compare-and-set loop; returns `APPLIED`, `DUPLICATE` or `STALE` |
| `MessageStore` | Storage contract with a version-checked write |
| `InMemoryMessageStore` | Thread-safe implementation for tests |

## Design notes

- `FAILED`, `UNDELIVERED` and `DELIVERED` share a rank on purpose: whichever terminal outcome arrives first wins and the others are ignored, instead of flip-flopping.
- `READ` outranks `DELIVERED`, so a read receipt can still arrive after delivery.
- Where a status cache sits in front of the database, the same version check applies to the cache write; the database stays the source of truth.
- Not included: HTTP endpoints, signature validation of provider callbacks, persistence adapters. They are deliberately outside this example.

## Run the tests

```bash
mvn verify
```

The tests cover in-order delivery, late and duplicate events, competing terminal states, 200 randomly shuffled lifecycles, and 1,600 callbacks processed concurrently on 8 threads that must all converge on the final state.

## License

MIT. See [LICENSE](LICENSE).
