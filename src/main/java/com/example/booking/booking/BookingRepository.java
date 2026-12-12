package com.example.booking.booking;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Persists interview slot bookings via JdbcClient. */
@Repository
public class BookingRepository {

    private final JdbcClient jdbc;

    public BookingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts a new booking; relies on PostgreSQL's unique constraint to reject races. */
    public BookingResponse insert(long slotId, String email) {
        return jdbc.sql("""
                INSERT INTO booking (slot_id, candidate_email)
                VALUES (:slotId, :email)
                RETURNING id, slot_id, candidate_email
                """)
                .param("slotId", slotId)
                .param("email", email)
                .query((rs, rowNum) -> new BookingResponse(
                        rs.getObject("id", UUID.class),
                        rs.getLong("slot_id"),
                        rs.getString("candidate_email")))
                .single();
    }
}
