package com.etutor.availability;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
class ScheduleRepository {
    private final JdbcClient sql;

    ScheduleRepository(JdbcClient sql) {
        this.sql = sql;
    }

    Schedule read(UUID tutor, String zone) {
        var settings = sql.sql("SELECT revision, duration_minutes, buffer_minutes FROM tutor_schedules WHERE tutor_id = ?")
                .param(tutor).query((r, i) -> new Schedule(zone, r.getLong(1), r.getInt(2), r.getInt(3),
                        new ArrayList<>(), new ArrayList<>())).optional();
        if (settings.isEmpty()) return new Schedule(zone, 0, 60, 0, List.of(), List.of());
        var schedule = settings.get();
        var days = sql.sql("""
                SELECT d.id, d.weekday, d.exception_date, w.start_minute, w.end_minute
                FROM tutor_schedule_days d LEFT JOIN tutor_schedule_windows w ON w.day_id = d.id
                WHERE d.tutor_id = ? ORDER BY d.weekday, d.exception_date, w.start_minute
                """).param(tutor).query((r, i) -> new DayRow(r.getObject(1, UUID.class),
                        r.getInt(2), r.getObject(3, LocalDate.class),
                        r.getObject(4) == null ? null : new Schedule.Window(r.getInt(4), r.getInt(5)))).list();
        UUID previous = null;
        List<Schedule.Window> windows = null;
        for (var row : days) {
            if (!row.id().equals(previous)) {
                previous = row.id();
                windows = new ArrayList<>();
                if (row.date() == null) schedule.weekly().add(new Schedule.Weekday(row.weekday(), windows));
                else schedule.exceptions().add(new Schedule.ExceptionDay(row.date(), windows));
            }
            if (row.window() != null) windows.add(row.window());
        }
        return schedule;
    }

    void replace(UUID tutor, Schedule schedule) {
        sql.sql("""
                INSERT INTO tutor_schedules VALUES (?, ?, ?, ?)
                ON CONFLICT (tutor_id) DO UPDATE SET duration_minutes = EXCLUDED.duration_minutes,
                    buffer_minutes = EXCLUDED.buffer_minutes, revision = EXCLUDED.revision
                """).params(tutor, schedule.durationMinutes(), schedule.bufferMinutes(), schedule.revision() + 1).update();
        sql.sql("DELETE FROM tutor_schedule_days WHERE tutor_id = ?").param(tutor).update();
        schedule.weekly().forEach(day -> insertDay(tutor, day.weekday(), null, day.windows()));
        schedule.exceptions().forEach(day -> insertDay(tutor, null, day.date(), day.windows()));
    }

    private void insertDay(UUID tutor, Integer weekday, LocalDate date, List<Schedule.Window> windows) {
        UUID id = UUID.randomUUID();
        sql.sql("INSERT INTO tutor_schedule_days VALUES (?, ?, ?, ?)")
                .param(1, id).param(2, tutor).param(3, weekday, java.sql.Types.INTEGER)
                .param(4, date, java.sql.Types.DATE).update();
        windows.forEach(window -> sql.sql("INSERT INTO tutor_schedule_windows VALUES (?, ?, ?)")
                .params(id, window.startMinute(), window.endMinute()).update());
    }

    private record DayRow(UUID id, int weekday, LocalDate date, Schedule.Window window) {}
}
