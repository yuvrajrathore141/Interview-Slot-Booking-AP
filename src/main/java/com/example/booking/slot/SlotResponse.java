package com.example.booking.slot;

import java.time.Instant;

/** Public representation of an available interview slot. */
public record SlotResponse(long id, Instant startsAt, Instant endsAt) {}
