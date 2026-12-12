package com.example.booking.slot;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes available interview slots. */
@RestController
@RequestMapping("/api/slots")
public class SlotController {

    private final SlotRepository slots;

    public SlotController(SlotRepository slots) {
        this.slots = slots;
    }

    @GetMapping
    public List<SlotResponse> listAvailable() {
        return slots.findAvailable();
    }
}
