package com.sabre.travelanywherebe.validators;

import java.time.LocalDate;
import java.time.Clock;
import java.time.format.DateTimeParseException;

public class FutureOrCurrentDateValidator {
    private final Clock clock;

    public FutureOrCurrentDateValidator() {
        this(Clock.systemDefaultZone());
    }

    public FutureOrCurrentDateValidator(Clock clock) {
        this.clock = clock;
    }

    public boolean isValid(String value) {
        if (value == null) {
            return true; // Null values are typically handled by @NotNull
        }
        try {
            LocalDate date = LocalDate.parse(value);
            return !date.isBefore(LocalDate.now(clock));
        } catch (DateTimeParseException e) {
            return false; // Invalid date format
        }
    }
}
