package com.example.booking.booking;

import com.example.booking.error.SlotAlreadyBooked;
import com.example.booking.error.SlotInPast;
import com.example.booking.error.SlotNotFound;
import com.example.booking.slot.SlotRepository;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** Translates database constraint outcomes into domain errors. */
@Service
public class BookingService {

    private final SlotRepository slots;
    private final BookingRepository bookings;

    public BookingService(SlotRepository slots, BookingRepository bookings) {
        this.slots = slots;
        this.bookings = bookings;
    }

    public BookingResponse book(long slotId, String email) {
        boolean isFuture = slots.findIsFuture(slotId)
                .orElseThrow(() -> new SlotNotFound(slotId));
        if (!isFuture) {
            throw new SlotInPast(slotId);
        }
        try {
            return bookings.insert(slotId, email.toLowerCase(Locale.ROOT));
        } catch (DuplicateKeyException e) {
            throw new SlotAlreadyBooked(slotId);
        }
    }
}
