package com.example.booking.error;

/** Thrown when the requested interview slot does not exist. */
public class SlotNotFound extends RuntimeException {
    public SlotNotFound(long slotId) {
        super("Slot not found: " + slotId);
    }
}
