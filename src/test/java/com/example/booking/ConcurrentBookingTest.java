package com.example.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBookingTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clearBookings() {
        jdbc.sql("DELETE FROM booking").update();
    }

    @Test
    void fiftyRequestsOneWinner() throws Exception {
        var http = HttpClient.newHttpClient();
        var ready = new CountDownLatch(50);
        var start = new CountDownLatch(1);
        var results = new ArrayList<Future<Integer>>(50);

        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 50; i++) {
                results.add(submitBooking(pool, http, ready, start, 1L, "user%d@example.com".formatted(i)));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
        }

        var codes = collectStatusCodes(results);
        assertEquals(1, Collections.frequency(codes, 201));
        assertEquals(49, Collections.frequency(codes, 409));
        assertEquals(1, jdbc.sql("SELECT count(*) FROM booking WHERE slot_id = 1")
                .query(Integer.class)
                .single());
    }

    @Test
    void fiftyRequestsEachForTwoSlotsAtOnce() throws Exception {
        var http = HttpClient.newHttpClient();
        var ready = new CountDownLatch(100);
        var start = new CountDownLatch(1);
        var slot1Results = new ArrayList<Future<Integer>>(50);
        var slot2Results = new ArrayList<Future<Integer>>(50);

        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 50; i++) {
                slot1Results.add(submitBooking(pool, http, ready, start, 1L, "slot1-user%d@example.com".formatted(i)));
                slot2Results.add(submitBooking(pool, http, ready, start, 2L, "slot2-user%d@example.com".formatted(i)));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
        }

        var slot1Codes = collectStatusCodes(slot1Results);
        var slot2Codes = collectStatusCodes(slot2Results);

        assertEquals(1, Collections.frequency(slot1Codes, 201));
        assertEquals(49, Collections.frequency(slot1Codes, 409));
        assertEquals(1, Collections.frequency(slot2Codes, 201));
        assertEquals(49, Collections.frequency(slot2Codes, 409));

        assertEquals(1, jdbc.sql("SELECT count(*) FROM booking WHERE slot_id = 1").query(Integer.class).single());
        assertEquals(1, jdbc.sql("SELECT count(*) FROM booking WHERE slot_id = 2").query(Integer.class).single());
        assertEquals(2, jdbc.sql("SELECT count(*) FROM booking").query(Integer.class).single());
    }

    private Future<Integer> submitBooking(
            java.util.concurrent.ExecutorService pool,
            HttpClient http,
            CountDownLatch ready,
            CountDownLatch start,
            long slotId,
            String email) {
        var body = "{\"candidateEmail\":\"%s\"}".formatted(email);
        var request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/slots/" + slotId + "/bookings"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return pool.submit(() -> {
            ready.countDown();
            start.await();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        });
    }

    private static List<Integer> collectStatusCodes(List<Future<Integer>> results) throws Exception {
        var codes = new ArrayList<Integer>(results.size());
        for (var result : results) {
            codes.add(result.get());
        }
        return codes;
    }
}
