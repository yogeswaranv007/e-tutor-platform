package com.etutor.availability;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

public record Schedule(
        @NotBlank @Size(max = 60) String timezone,
        @PositiveOrZero long revision,
        @Min(15) @Max(120) int durationMinutes,
        @Min(0) @Max(60) int bufferMinutes,
        @NotNull @Size(max = 7) List<@NotNull @Valid Weekday> weekly,
        @NotNull @Size(max = 366) List<@NotNull @Valid ExceptionDay> exceptions
) {
    public record Weekday(@Min(1) @Max(7) int weekday,
                          @NotNull @Size(min = 1, max = 12) List<@NotNull @Valid Window> windows) {}
    public record ExceptionDay(@NotNull LocalDate date,
                               @NotNull @Size(max = 12) List<@NotNull @Valid Window> windows) {}
    public record Window(@Min(0) @Max(1439) int startMinute,
                         @Min(1) @Max(1440) int endMinute) {}
}
