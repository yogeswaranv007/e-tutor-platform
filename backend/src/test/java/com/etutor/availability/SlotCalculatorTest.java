package com.etutor.availability;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class SlotCalculatorTest {
    @Test
    void springGapSkipsMissingTimesAndFallOverlapOffersBothOccurrences() {
        var schedule = new Schedule("America/New_York", 1, 30, 0,
                List.of(new Schedule.Weekday(7, List.of(new Schedule.Window(60, 240)))), List.of());
        var spring = SlotCalculator.calculate(schedule, LocalDate.parse("2026-03-08"), 1, Instant.EPOCH, List.of());
        assertThat(spring).extracting(SlotCalculator.Slot::start).containsExactly(
                Instant.parse("2026-03-08T06:00:00Z"), Instant.parse("2026-03-08T06:30:00Z"),
                Instant.parse("2026-03-08T07:00:00Z"), Instant.parse("2026-03-08T07:30:00Z"));
        var fall = SlotCalculator.calculate(schedule, LocalDate.parse("2026-11-01"), 1, Instant.EPOCH, List.of());
        assertThat(fall).hasSize(8).extracting(SlotCalculator.Slot::start).contains(
                Instant.parse("2026-11-01T05:00:00Z"), Instant.parse("2026-11-01T06:00:00Z"));
        assertThat(fall).allMatch(slot -> Duration.between(slot.start(), slot.end()).toMinutes() == 30);
    }

    @Test
    void pastSlotsClosuresAndOccupiedIntervalsAreExcluded() {
        var monday = LocalDate.parse("2026-11-30");
        var schedule = new Schedule("Asia/Kolkata", 1, 30, 15,
                List.of(new Schedule.Weekday(1, List.of(new Schedule.Window(540, 720),
                        new Schedule.Window(780, 870))), new Schedule.Weekday(2, List.of(new Schedule.Window(540, 720)))),
                List.of(new Schedule.ExceptionDay(monday.plusDays(1), List.of()),
                        new Schedule.ExceptionDay(monday.plusDays(2), List.of(new Schedule.Window(600, 630)))));
        var results = SlotCalculator.calculate(schedule, monday, 3, Instant.parse("2026-11-30T03:30:00Z"),
                List.of(new BookingConflicts.Occupied(Instant.parse("2026-11-30T04:55:00Z"),
                        Instant.parse("2026-11-30T05:25:00Z"))));
        assertThat(results).extracting(SlotCalculator.Slot::start).containsExactly(
                Instant.parse("2026-11-30T05:45:00Z"), Instant.parse("2026-11-30T07:30:00Z"),
                Instant.parse("2026-11-30T08:15:00Z"), Instant.parse("2026-12-02T04:30:00Z"));
    }
}
