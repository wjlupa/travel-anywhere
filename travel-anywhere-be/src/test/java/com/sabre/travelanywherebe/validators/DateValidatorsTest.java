package com.sabre.travelanywherebe.validators;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class DateValidatorsTest {
    private static final LocalDate TODAY = LocalDate.of(2028, 2, 29);
    private static final Clock MIDDAY = Clock.fixed(Instant.parse("2028-02-29T12:00:00Z"), ZoneOffset.UTC);
    private final FutureOrCurrentDateValidator todayAllowed = new FutureOrCurrentDateValidator(MIDDAY);
    private final FutureDateValidator strictlyFuture = new FutureDateValidator(MIDDAY);

    @Test
    void checksYesterdayTodayAndTomorrowForBothValidators() {
        assertThat(todayAllowed.isValid(TODAY.minusDays(1).toString())).isFalse();
        assertThat(todayAllowed.isValid(TODAY.toString())).isTrue();
        assertThat(todayAllowed.isValid(TODAY.plusDays(1).toString())).isTrue();

        assertThat(strictlyFuture.isValid(TODAY.minusDays(1).toString())).isFalse();
        assertThat(strictlyFuture.isValid(TODAY.toString())).isFalse();
        assertThat(strictlyFuture.isValid(TODAY.plusDays(1).toString())).isTrue();
    }

    @Test
    void handlesLeapDayOnlyInLeapYears() {
        assertThat(todayAllowed.isValid("2028-02-29")).isTrue();
        assertThat(todayAllowed.isValid("2027-02-29")).isFalse();
    }

    @Test
    void rejectsPastDatesAndMalformedOrImpossibleDates() {
        assertThat(todayAllowed.isValid("2020-01-01")).isFalse();
        for (String invalid : new String[]{"29-02-2028", "not-a-date", "", "2026-02-30", "2026-13-01"}) {
            assertThat(todayAllowed.isValid(invalid)).as("%s should be invalid", invalid).isFalse();
            assertThat(strictlyFuture.isValid(invalid)).as("%s should be invalid", invalid).isFalse();
        }
        assertThat(todayAllowed.isValid(null)).isTrue();
        assertThat(strictlyFuture.isValid(null)).isTrue();
    }

    @Test
    void usesInjectedClockAcrossMidnight() {
        Clock justBeforeMidnight = Clock.fixed(Instant.parse("2030-06-14T23:59:59Z"), ZoneOffset.UTC);
        Clock justAfterMidnight = Clock.fixed(Instant.parse("2030-06-15T00:00:01Z"), ZoneOffset.UTC);

        assertThat(new FutureOrCurrentDateValidator(justBeforeMidnight).isValid("2030-06-14")).isTrue();
        assertThat(new FutureDateValidator(justBeforeMidnight).isValid("2030-06-15")).isTrue();
        assertThat(new FutureOrCurrentDateValidator(justAfterMidnight).isValid("2030-06-14")).isFalse();
        assertThat(new FutureOrCurrentDateValidator(justAfterMidnight).isValid("2030-06-15")).isTrue();
        assertThat(new FutureDateValidator(justAfterMidnight).isValid("2030-06-15")).isFalse();
        assertThat(new FutureDateValidator(justAfterMidnight).isValid("2030-06-16")).isTrue();
    }
}
