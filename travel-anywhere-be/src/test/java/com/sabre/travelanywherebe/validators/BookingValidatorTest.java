package com.sabre.travelanywherebe.validators;

import com.sabre.academy.booking.model.Booking;
import com.sabre.academy.booking.model.CreateBookingRequest;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingValidatorTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-01T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.now(CLOCK);

    @Test
    void acceptsDisjointDatesDifferentEmailAndEmptyExistingList() {
        assertValid("traveler@example.com", TODAY.plusDays(2), TODAY.plusDays(4), List.of());
        assertValid("traveler@example.com", TODAY.plusDays(11), TODAY.plusDays(13),
                List.of(existing("traveler@example.com", TODAY.plusDays(2), TODAY.plusDays(4))));
        assertValid("other@example.com", TODAY.plusDays(2), TODAY.plusDays(4),
                List.of(existing("traveler@example.com", TODAY.plusDays(2), TODAY.plusDays(4))));
    }

    @Test
    void rejectsOverlappingContainedContainingAndIdenticalRanges() {
        Booking existing = existing("traveler@example.com", TODAY.plusDays(5), TODAY.plusDays(10));
        assertConflict(TODAY.plusDays(4), TODAY.plusDays(7), List.of(existing));
        assertConflict(TODAY.plusDays(6), TODAY.plusDays(8), List.of(existing));
        assertConflict(TODAY.plusDays(3), TODAY.plusDays(12), List.of(existing));
        assertConflict(TODAY.plusDays(5), TODAY.plusDays(10), List.of(existing));
    }

    // REQUIREMENTS UNCLEAR: the hotel convention treats checkout as available for a new check-in,
    // but the requirements do not define whether a shared boundary day conflicts. We expect no conflict.
    //
    // NOTE: because the test may fail, it should be skipped or disabled before running 'maven install'
    @Tag("requirements-unclear")
    @Test
    void sharedCheckoutAndCheckinDayIsAvailableInBothOrders() {
        assertValid("traveler@example.com", TODAY.plusDays(10), TODAY.plusDays(12),
                List.of(existing("traveler@example.com", TODAY.plusDays(5), TODAY.plusDays(10))));
        assertValid("traveler@example.com", TODAY.plusDays(3), TODAY.plusDays(5),
                List.of(existing("traveler@example.com", TODAY.plusDays(5), TODAY.plusDays(10))));
    }

    @Test
    void oneFreeDayBetweenBookingsIsNotAConflict() {
        assertValid("traveler@example.com", TODAY.plusDays(12), TODAY.plusDays(14),
                List.of(existing("traveler@example.com", TODAY.plusDays(5), TODAY.plusDays(10))));
    }

    @Test
    void emailComparisonIsCaseSensitive() {
        assertValid("TRAVELER@example.com", TODAY.plusDays(6), TODAY.plusDays(8),
                List.of(existing("traveler@example.com", TODAY.plusDays(5), TODAY.plusDays(10))));
    }

    private static void assertValid(String email, LocalDate start, LocalDate end, List<Booking> existing) {
        assertThatCode(() -> BookingValidator.validateCreateBookingRequest(request(email, start, end), existing, CLOCK))
                .doesNotThrowAnyException();
    }

    private static void assertConflict(LocalDate start, LocalDate end, List<Booking> existing) {
        assertThatThrownBy(() -> BookingValidator.validateCreateBookingRequest(
                request("traveler@example.com", start, end), existing, CLOCK))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    private static CreateBookingRequest request(String email, LocalDate start, LocalDate end) {
        CreateBookingRequest request = new CreateBookingRequest();
        request.setHotelId("hotel-1");
        request.setHotelName("Test Hotel");
        request.setEmail(email);
        request.setStartDate(start);
        request.setEndDate(end);
        request.setNumberOfGuests(1);
        return request;
    }

    private static Booking existing(String email, LocalDate start, LocalDate end) {
        Booking booking = new Booking();
        booking.setEmail(email);
        booking.setStartDate(start);
        booking.setEndDate(end);
        return booking;
    }
}
