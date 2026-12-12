package com.example.booking.booking;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Request payload for booking an interview slot. */
public record BookingRequest(@NotBlank @Email String candidateEmail) {}
