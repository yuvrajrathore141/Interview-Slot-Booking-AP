package com.example.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BookingApiTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void clearBookings() {
        jdbc.sql("DELETE FROM booking").update();
    }

    @Test
    void listsThreeSeededFutureSlotsOrderedByStartTime() throws Exception {
        var res = get("/api/slots");
        assertEquals(200, res.statusCode());

        List<String> startsAt = JsonPath.read(res.body(), "$[*].startsAt");
        assertEquals(3, startsAt.size());
        for (int i = 1; i < startsAt.size(); i++) {
            assertTrue(Instant.parse(startsAt.get(i - 1)).isBefore(Instant.parse(startsAt.get(i))));
        }
    }

    @Test
    void bookedSlotDisappearsFromList() throws Exception {
        var initialList = get("/api/slots");
        assertEquals(200, initialList.statusCode());
        List<Integer> initialIds = JsonPath.read(initialList.body(), "$[*].id");
        assertTrue(initialIds.contains(1));

        var bookRes = post("/api/slots/1/bookings", "{\"candidateEmail\":\"Alice@Example.COM\"}");
        assertEquals(201, bookRes.statusCode());
        assertEquals("alice@example.com", JsonPath.read(bookRes.body(), "$.candidateEmail"));
        assertNotNull(JsonPath.read(bookRes.body(), "$.bookingId"));

        var afterBookList = get("/api/slots");
        List<Integer> afterBookIds = JsonPath.read(afterBookList.body(), "$[*].id");
        assertFalse(afterBookIds.contains(1));
    }

    @Test
    void alreadyBookedSlotReturns409ProblemDetail() throws Exception {
        assertEquals(201, post("/api/slots/1/bookings", "{\"candidateEmail\":\"first@example.com\"}").statusCode());

        var conflict = post("/api/slots/1/bookings", "{\"candidateEmail\":\"second@example.com\"}");
        assertEquals(409, conflict.statusCode());
        assertEquals(409, JsonPath.<Integer>read(conflict.body(), "$.status"));
        assertNotNull(JsonPath.read(conflict.body(), "$.detail"));
    }

    @Test
    void invalidEmailReturns400ProblemDetail() throws Exception {
        var invalid = post("/api/slots/1/bookings", "{\"candidateEmail\":\"not-an-email\"}");
        assertEquals(400, invalid.statusCode());
        assertEquals(400, JsonPath.<Integer>read(invalid.body(), "$.status"));

        var missing = post("/api/slots/1/bookings", "{}");
        assertEquals(400, missing.statusCode());
        assertEquals(400, JsonPath.<Integer>read(missing.body(), "$.status"));
    }

    @Test
    void unknownSlotReturns404ProblemDetail() throws Exception {
        var res = post("/api/slots/99999/bookings", "{\"candidateEmail\":\"a@example.com\"}");
        assertEquals(404, res.statusCode());
        assertEquals(404, JsonPath.<Integer>read(res.body(), "$.status"));
        assertNotNull(JsonPath.read(res.body(), "$.detail"));
    }

    @Test
    void pastSlotReturns409ProblemDetail() throws Exception {
        long pastSlotId = jdbc.sql("""
                INSERT INTO slot (starts_at, ends_at)
                VALUES ('2020-01-01T10:00:00Z', '2020-01-01T10:45:00Z')
                RETURNING id
                """)
                .query(Long.class)
                .single();
        try {
            var res = post("/api/slots/" + pastSlotId + "/bookings", "{\"candidateEmail\":\"a@example.com\"}");
            assertEquals(409, res.statusCode());
            assertEquals(409, JsonPath.<Integer>read(res.body(), "$.status"));
            assertNotNull(JsonPath.read(res.body(), "$.detail"));
        } finally {
            jdbc.sql("DELETE FROM slot WHERE id = :id").param("id", pastSlotId).update();
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
