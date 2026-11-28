package com.etutor.availability;

import com.etutor.common.exception.*;
import com.etutor.user.Role;
import com.etutor.user.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
public class AvailabilityService {
    private final ScheduleRepository schedules;
    private final UserRepository users;
    private final JdbcClient sql;
    private final ObjectProvider<BookingConflicts> conflicts;

    AvailabilityService(ScheduleRepository schedules, UserRepository users, JdbcClient sql,
                        ObjectProvider<BookingConflicts> conflicts) {
        this.schedules = schedules;
        this.users = users;
        this.sql = sql;
        this.conflicts = conflicts;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Schedule read(UUID tutor) {
        return schedules.read(tutor, zone(tutor));
    }

    @Transactional
    public Schedule replace(UUID tutor, Schedule request) {
        users.findLockedById(tutor).filter(user -> user.isEnabled() && user.getRole() == Role.TUTOR)
                .orElseThrow(() -> new UnauthorizedException("Active tutor account required"));
        String zone = zone(tutor);
        if (!zone.equals(request.timezone())) throw new ConflictException("Your profile timezone changed. Reload the schedule.");
        if (schedules.read(tutor, zone).revision() != request.revision()) {
            throw new ConflictException("This schedule changed. Reload before saving.");
        }
        LocalDate today = LocalDate.now(ZoneId.of(zone));
        var weekdays = new HashSet<Integer>();
        for (var day : request.weekly()) {
            if (!weekdays.add(day.weekday())) throw new BadRequestException("Each weekday can appear only once");
            validateWindows(day.windows());
        }
        var dates = new HashSet<LocalDate>();
        for (var day : request.exceptions()) {
            if (day.date().isAfter(today.plusYears(1)) || day.date().isBefore(today.minusYears(1))) {
                throw new BadRequestException("Exception dates must be within one year of today");
            }
            if (!dates.add(day.date())) throw new BadRequestException("Each exception date can appear only once");
            validateWindows(day.windows());
        }
        schedules.replace(tutor, request);
        return schedules.read(tutor, zone);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Slots slots(UUID tutor, LocalDate from, int days) {
        Schedule schedule = read(tutor);
        ZoneId zone = ZoneId.of(schedule.timezone());
        Instant now = Instant.now();
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate first = from == null ? today : from;
        if (days < 1 || days > 14 || first.isBefore(today.minusDays(1)) || first.isAfter(today.plusDays(90))) {
            throw new BadRequestException("Choose a range of 1–14 days starting within the next 90 days");
        }
        return new Slots(schedule.timezone(), schedule.durationMinutes(), first,
                calculate(tutor, schedule, first, days, now));
    }

    /** Called inside the booking transaction after locking the tutor's user row. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public ReservableSlot requireSlot(UUID tutor, Instant start) {
        Schedule schedule = read(tutor);
        ZoneId zone = ZoneId.of(schedule.timezone());
        Instant now = Instant.now();
        LocalDate today = now.atZone(zone).toLocalDate();
        if (!start.isAfter(now) || !start.isBefore(today.plusDays(104).atStartOfDay(zone).toInstant())) {
            throw new ConflictException("This slot is no longer available");
        }
        var match = calculate(tutor, schedule, start.atZone(zone).toLocalDate(), 1, now).stream()
                .filter(slot -> slot.start().equals(start)).findFirst()
                .orElseThrow(() -> new ConflictException("This slot is no longer available"));
        return new ReservableSlot(match.end(), schedule.timezone(), schedule.durationMinutes(), schedule.bufferMinutes());
    }

    private List<SlotCalculator.Slot> calculate(UUID tutor, Schedule schedule, LocalDate first, int days, Instant now) {
        ZoneId zone = ZoneId.of(schedule.timezone());
        Duration buffer = Duration.ofMinutes(schedule.bufferMinutes());
        var occupied = conflicts.orderedStream().flatMap(source -> source.find(tutor,
                first.atStartOfDay(zone).toInstant().minus(buffer),
                first.plusDays(days).atStartOfDay(zone).toInstant().plus(buffer)).stream()).toList();
        return SlotCalculator.calculate(schedule, first, days, now, occupied);
    }

    private String zone(UUID tutor) {
        return sql.sql("""
                SELECT p.timezone FROM tutor_profiles p JOIN users u ON u.id = p.user_id
                WHERE p.user_id = ? AND u.enabled AND u.role = 'TUTOR'
                """).param(tutor).query(String.class).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));
    }

    private static void validateWindows(List<Schedule.Window> windows) {
        int previousEnd = 0;
        for (var window : windows.stream().sorted(Comparator.comparingInt(Schedule.Window::startMinute)).toList()) {
            if (window.startMinute() >= window.endMinute()) throw new BadRequestException("Window end must follow its start");
            if (window.startMinute() < previousEnd) throw new BadRequestException("Availability windows overlap");
            previousEnd = window.endMinute();
        }
    }

    record Slots(String timezone, int durationMinutes, LocalDate from, List<SlotCalculator.Slot> slots) {}
    public record ReservableSlot(Instant end, String timezone, int durationMinutes, int bufferMinutes) {}
}
