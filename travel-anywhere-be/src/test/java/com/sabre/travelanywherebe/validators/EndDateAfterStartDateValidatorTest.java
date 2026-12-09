package com.sabre.travelanywherebe.validators;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EndDateAfterStartDateValidatorTest {
    private final EndDateAfterStartDateValidator validator = new EndDateAfterStartDateValidator();

    @Test
    void acceptsLaterEndDateIncludingAcrossYearBoundary() {
        assertThat(validator.isValid("2030-03-10", "2030-03-14")).isTrue();
        assertThat(validator.isValid("2030-12-31", "2031-01-01")).isTrue();
    }

    @Test
    void rejectsEarlierOrEqualEndDate() {
        assertThat(validator.isValid("2030-03-10", "2030-03-09")).isFalse();
        assertThat(validator.isValid("2030-03-10", "2030-03-10")).isFalse();
        assertThat(validator.isValid("2030-03-10", "2030-03-11")).isTrue();
    }

    @Test
    void rejectsMalformedDatesAndLeavesMissingDatesToNotNullValidation() {
        assertThat(validator.isValid("10-03-2030", "2030-03-11")).isFalse();
        assertThat(validator.isValid("2030-03-10", "invalid")).isFalse();
        assertThat(validator.isValid(null, "2030-03-11")).isTrue();
        assertThat(validator.isValid("2030-03-10", null)).isTrue();
    }
}
