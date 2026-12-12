package com.example.booking.slot;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Queries interview slots using plain SQL via JdbcClient. */
@Repository
public class SlotRepository {

    private final JdbcClient jdbc;

    public SlotRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns future slots that have no booking, ordered by start time. */
    public List<SlotResponse> findAvailable() {
        return jdbc.sql("""
                SELECT s.id, s.starts_at, s.ends_at
                FROM slot s
                WHERE s.starts_at > now()
                  AND NOT EXISTS (
                    SELECT 1 FROM booking b
                    WHERE b.slot_id = s.id
                  )
                ORDER BY s.starts_at
                """)
                .query((rs, rowNum) -> new SlotResponse(
                        rs.getLong("id"),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    /**
     * Returns whether the slot exists and is in the future.
     * Empty means the slot does not exist; {@code false} means it is in the past.
     */
    public Optional<Boolean> findIsFuture(long slotId) {
        return jdbc.sql("SELECT starts_at > now() FROM slot WHERE id = :slotId")
                .param("slotId", slotId)
                .query(Boolean.class)
                .optional();
    }
}
