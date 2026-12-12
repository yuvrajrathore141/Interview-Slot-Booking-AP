package com.example.booking.error;

/** Thrown when attempting to book a slot whose start time is in the past. */
public class SlotInPast extends RuntimeException {
    public SlotInPast(long slotId) {
        super("Slot is in the past: " + slotId);
    }
}
