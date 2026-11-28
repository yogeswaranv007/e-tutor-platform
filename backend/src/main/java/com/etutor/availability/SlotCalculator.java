package com.etutor.availability;

import java.time.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class SlotCalculator {
    record Slot(Instant start, Instant end) {}

    static List<Slot> calculate(Schedule schedule, LocalDate from, int days, Instant now,
                                List<BookingConflicts.Occupied> occupied) {
        ZoneId zone = ZoneId.of(schedule.timezone());
        var rules = zone.getRules();
        Map<Integer, List<Schedule.Window>> weekly = schedule.weekly().stream()
                .collect(Collectors.toMap(Schedule.Weekday::weekday, Schedule.Weekday::windows));
        Map<LocalDate, List<Schedule.Window>> exceptions = schedule.exceptions().stream()
                .collect(Collectors.toMap(Schedule.ExceptionDay::date, Schedule.ExceptionDay::windows));
        List<Slot> slots = new ArrayList<>();
        int duration = schedule.durationMinutes();
        int stride = duration + schedule.bufferMinutes();
        for (int day = 0; day < days; day++) {
            LocalDate date = from.plusDays(day);
            var windows = exceptions.getOrDefault(date, weekly.getOrDefault(date.getDayOfWeek().getValue(), List.of()));
            for (var window : windows) {
                for (int minute = window.startMinute(); minute + duration <= window.endMinute(); minute += stride) {
                    LocalDateTime localStart = date.atStartOfDay().plusMinutes(minute);
                    LocalDateTime localEnd = localStart.plusMinutes(duration);
                    // Keep each real occurrence with the advertised elapsed duration.
                    for (var offset : rules.getValidOffsets(localStart)) {
                        Instant start = localStart.toInstant(offset);
                        Instant end = localEnd.toInstant(offset);
                        var transition = rules.nextTransition(start);
                        if (transition != null && transition.getInstant().isBefore(end)) continue;
                        Instant bufferedEnd = end.plus(Duration.ofMinutes(schedule.bufferMinutes()));
                        if (start.isAfter(now) && occupied.stream().noneMatch(block ->
                                start.isBefore(block.end()) && bufferedEnd.isAfter(block.start()))) {
                            slots.add(new Slot(start, end));
                        }
                    }
                }
            }
        }
        return slots.stream().sorted(Comparator.comparing(Slot::start)).toList();
    }
}
