package com.portfolio.booking.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.portfolio.booking.availability.AvailabilityService.DateException;
import com.portfolio.booking.availability.AvailabilityService.Interval;
import com.portfolio.booking.availability.AvailabilityService.LocalWindow;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvailabilityCalculatorTests {

    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void weeklyWindowsRecurAndAreClippedToTheHalfOpenQueryRange() {
        var schedule = AvailabilityCalculator.schedule(
                UTC,
                List.of(weekly(DayOfWeek.MONDAY, "09:00", "17:00")),
                List.of());

        assertThat(schedule.intervals(
                instant("2026-12-07T12:00:00Z"), instant("2026-12-14T10:00:00Z")))
                .containsExactly(
                        interval("2026-12-07T12:00:00Z", "2026-12-07T17:00:00Z"),
                        interval("2026-12-14T09:00:00Z", "2026-12-14T10:00:00Z"));
    }

    @Test
    void touchingQueryBoundariesDoNotCreateZeroLengthIntervals() {
        var schedule = AvailabilityCalculator.schedule(
                UTC,
                List.of(weekly(DayOfWeek.MONDAY, "09:00", "10:00")),
                List.of());

        assertThat(schedule.intervals(
                instant("2026-12-07T10:00:00Z"), instant("2026-12-07T11:00:00Z")))
                .isEmpty();
        assertThat(schedule.intervals(
                instant("2026-12-07T08:00:00Z"), instant("2026-12-07T09:00:00Z")))
                .isEmpty();
    }

    @Test
    void exceptionsReplaceRecurringWindowsAndMayCloseTheDate() {
        var schedule = AvailabilityCalculator.schedule(
                UTC,
                List.of(weekly(DayOfWeek.MONDAY, "09:00", "17:00")),
                List.of(
                        new DateException(LocalDate.parse("2026-12-07"), List.of()),
                        new DateException(
                                LocalDate.parse("2026-12-14"),
                                List.of(local("13:00", "15:00")))));

        assertThat(schedule.intervals(
                instant("2026-12-07T00:00:00Z"), instant("2026-12-15T00:00:00Z")))
                .containsExactly(interval("2026-12-14T13:00:00Z", "2026-12-14T15:00:00Z"));
    }

    @Test
    void adjacentWindowsAreValidButOverlappingWindowsAreRejected() {
        assertThat(AvailabilityCalculator.schedule(
                        UTC,
                        List.of(
                                weekly(DayOfWeek.MONDAY, "09:00", "10:00"),
                                weekly(DayOfWeek.MONDAY, "10:00", "11:00")),
                        List.of())
                .intervals(instant("2026-12-07T00:00:00Z"), instant("2026-12-08T00:00:00Z")))
                .containsExactly(
                        interval("2026-12-07T09:00:00Z", "2026-12-07T10:00:00Z"),
                        interval("2026-12-07T10:00:00Z", "2026-12-07T11:00:00Z"));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> AvailabilityCalculator.schedule(
                        UTC,
                        List.of(
                                weekly(DayOfWeek.MONDAY, "09:00", "10:01"),
                                weekly(DayOfWeek.MONDAY, "10:00", "11:00")),
                        List.of()))
                .withMessageContaining("overlap");
    }

    @Test
    void nonexistentGapBoundariesShiftForwardByTheTransitionDuration() {
        var schedule = AvailabilityCalculator.schedule(
                ZoneId.of("Europe/Berlin"),
                List.of(weekly(DayOfWeek.SUNDAY, "02:15", "03:30")),
                List.of());

        assertThat(schedule.intervals(
                instant("2026-03-29T00:00:00Z"), instant("2026-03-29T04:00:00Z")))
                .containsExactly(interval("2026-03-29T01:15:00Z", "2026-03-29T01:30:00Z"));
    }

    @Test
    void ambiguousOverlapUsesEarlierOffsetForStartAndLaterOffsetForEnd() {
        var schedule = AvailabilityCalculator.schedule(
                ZoneId.of("Europe/Berlin"),
                List.of(weekly(DayOfWeek.SUNDAY, "02:15", "02:45")),
                List.of());

        assertThat(schedule.intervals(
                instant("2026-10-25T00:00:00Z"), instant("2026-10-25T04:00:00Z")))
                .containsExactly(interval("2026-10-25T00:15:00Z", "2026-10-25T01:45:00Z"));
    }

    private static WeeklyWindow weekly(DayOfWeek day, String start, String end) {
        return new WeeklyWindow(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static LocalWindow local(String start, String end) {
        return new LocalWindow(LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Instant instant(String value) {
        return Instant.parse(value);
    }

    private static Interval interval(String start, String end) {
        return new Interval(instant(start), instant(end));
    }
}
