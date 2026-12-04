package com.portfolio.booking.availability;

import com.portfolio.booking.availability.AvailabilityService.DateException;
import com.portfolio.booking.availability.AvailabilityService.Interval;
import com.portfolio.booking.availability.AvailabilityService.LocalWindow;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class AvailabilityCalculator {

    private AvailabilityCalculator() {
    }

    static Schedule schedule(
            ZoneId zoneId, List<WeeklyWindow> weeklyWindows, List<DateException> exceptions) {
        Objects.requireNonNull(zoneId, "zoneId");
        List<WeeklyWindow> weekly = validateWeekly(weeklyWindows);
        Map<LocalDate, List<LocalWindow>> byDate = new HashMap<>();
        for (DateException exception : List.copyOf(Objects.requireNonNull(exceptions, "exceptions"))) {
            if (byDate.put(exception.date(), validateLocal(exception.windows())) != null) {
                throw new IllegalArgumentException("duplicate exception date: " + exception.date());
            }
        }
        return new Schedule(zoneId, weekly, Map.copyOf(byDate));
    }

    static List<WeeklyWindow> validateWeekly(List<WeeklyWindow> windows) {
        List<WeeklyWindow> sorted = List.copyOf(Objects.requireNonNull(windows, "windows")).stream()
                .sorted(Comparator.comparing(WeeklyWindow::dayOfWeek)
                        .thenComparing(WeeklyWindow::startTime))
                .toList();
        for (int index = 1; index < sorted.size(); index++) {
            WeeklyWindow previous = sorted.get(index - 1);
            WeeklyWindow current = sorted.get(index);
            if (previous.dayOfWeek() == current.dayOfWeek()
                    && current.startTime().isBefore(previous.endTime())) {
                throw new IllegalArgumentException("weekly windows overlap on " + current.dayOfWeek());
            }
        }
        return sorted;
    }

    static List<LocalWindow> validateLocal(List<LocalWindow> windows) {
        List<LocalWindow> sorted = List.copyOf(Objects.requireNonNull(windows, "windows")).stream()
                .sorted(Comparator.comparing(LocalWindow::startTime))
                .toList();
        for (int index = 1; index < sorted.size(); index++) {
            if (sorted.get(index).startTime().isBefore(sorted.get(index - 1).endTime())) {
                throw new IllegalArgumentException("exception windows overlap");
            }
        }
        return sorted;
    }

    record Schedule(
            ZoneId zoneId,
            List<WeeklyWindow> weeklyWindows,
            Map<LocalDate, List<LocalWindow>> exceptions) {

        List<Interval> intervals(Instant rangeStart, Instant rangeEnd) {
            Objects.requireNonNull(rangeStart, "rangeStart");
            Objects.requireNonNull(rangeEnd, "rangeEnd");
            if (!rangeStart.isBefore(rangeEnd)) {
                throw new IllegalArgumentException("range start must be before end");
            }
            LocalDate firstDate = LocalDateTime.ofInstant(rangeStart, zoneId).toLocalDate();
            LocalDate lastDate = LocalDateTime.ofInstant(rangeEnd, zoneId).toLocalDate();
            List<Interval> result = new ArrayList<>();
            for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
                LocalDate currentDate = date;
                List<LocalWindow> windows = exceptions.containsKey(date)
                        ? exceptions.get(date)
                        : weeklyWindows.stream()
                                .filter(window -> window.dayOfWeek() == currentDate.getDayOfWeek())
                                .map(window -> new LocalWindow(window.startTime(), window.endTime()))
                                .toList();
                for (LocalWindow window : windows) {
                    Instant start = resolve(date.atTime(window.startTime()), true);
                    Instant end = resolve(date.atTime(window.endTime()), false);
                    Instant clippedStart = start.isBefore(rangeStart) ? rangeStart : start;
                    Instant clippedEnd = end.isAfter(rangeEnd) ? rangeEnd : end;
                    if (clippedStart.isBefore(clippedEnd)) {
                        addNonOverlapping(result, new Interval(clippedStart, clippedEnd));
                    }
                }
            }
            return List.copyOf(result);
        }

        /*
         * Normal boundaries use their sole offset. Gap boundaries move forward by the
         * transition duration. Overlaps use offset-before for starts and offset-after
         * for ends so the complete advertised local interval remains available.
         */
        private Instant resolve(LocalDateTime boundary, boolean start) {
            ZoneRules rules = zoneId.getRules();
            List<ZoneOffset> offsets = rules.getValidOffsets(boundary);
            if (offsets.size() == 1) {
                return boundary.toInstant(offsets.getFirst());
            }
            ZoneOffsetTransition transition = rules.getTransition(boundary);
            if (offsets.isEmpty()) {
                LocalDateTime shifted = boundary.plus(transition.getDuration());
                return shifted.toInstant(transition.getOffsetAfter());
            }
            return boundary.toInstant(start
                    ? transition.getOffsetBefore()
                    : transition.getOffsetAfter());
        }

        private static void addNonOverlapping(List<Interval> intervals, Interval candidate) {
            if (intervals.isEmpty()) {
                intervals.add(candidate);
                return;
            }
            Interval previous = intervals.getLast();
            if (candidate.start().isBefore(previous.end())) {
                intervals.set(
                        intervals.size() - 1,
                        new Interval(previous.start(), candidate.end().isAfter(previous.end())
                                ? candidate.end()
                                : previous.end()));
            } else {
                intervals.add(candidate);
            }
        }
    }
}
