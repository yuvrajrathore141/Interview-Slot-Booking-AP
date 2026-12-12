package com.example.booking.booking;

import java.util.UUID;

/** Response payload returned after a successful booking. */
public record BookingResponse(UUID bookingId, long slotId, String candidateEmail) {}
