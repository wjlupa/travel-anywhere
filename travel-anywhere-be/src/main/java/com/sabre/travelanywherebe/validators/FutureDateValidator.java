package com.sabre.travelanywherebe.validators;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;
import java.time.Clock;
import java.time.format.DateTimeParseException;

public class FutureDateValidator {
    private final Clock clock;

    public FutureDateValidator() {
        this(Clock.systemDefaultZone());
    }

    public FutureDateValidator(Clock clock) {
        this.clock = clock;
    }

    public boolean isValid(String value) {
        if (value == null) {
            return true; // Null values are typically handled by @NotNull
        }
        try {
            LocalDate date = LocalDate.parse(value);
            return date.isAfter(LocalDate.now(clock));
        } catch (DateTimeParseException e) {
            return false; // Invalid date format
        }
    }
}
