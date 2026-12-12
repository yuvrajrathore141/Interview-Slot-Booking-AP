package com.example.booking.error;

/** Thrown when an active booking already exists for the requested slot. */
public class SlotAlreadyBooked extends RuntimeException {
    public SlotAlreadyBooked(long slotId) {
        super("Slot already booked: " + slotId);
    }
}
