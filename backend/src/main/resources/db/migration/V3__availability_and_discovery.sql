CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE tutor_schedules (
    tutor_id UUID PRIMARY KEY REFERENCES tutor_profiles(user_id) ON DELETE CASCADE,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes BETWEEN 15 AND 120),
    buffer_minutes INTEGER NOT NULL CHECK (buffer_minutes BETWEEN 0 AND 60),
    revision BIGINT NOT NULL CHECK (revision > 0)
);

CREATE TABLE tutor_schedule_days (
    id UUID PRIMARY KEY,
    tutor_id UUID NOT NULL REFERENCES tutor_schedules(tutor_id) ON DELETE CASCADE,
    weekday INTEGER CHECK (weekday BETWEEN 1 AND 7),
    exception_date DATE,
    CHECK ((weekday IS NULL) <> (exception_date IS NULL)),
    UNIQUE (tutor_id, weekday),
    UNIQUE (tutor_id, exception_date)
);

CREATE TABLE tutor_schedule_windows (
    day_id UUID NOT NULL REFERENCES tutor_schedule_days(id) ON DELETE CASCADE,
    start_minute INTEGER NOT NULL CHECK (start_minute BETWEEN 0 AND 1439),
    end_minute INTEGER NOT NULL CHECK (end_minute BETWEEN 1 AND 1440),
    CHECK (start_minute < end_minute),
    EXCLUDE USING gist (day_id WITH =, int4range(start_minute, end_minute) WITH &&)
);

ALTER TABLE tutor_profiles ADD COLUMN search_document TSVECTOR GENERATED ALWAYS AS (
    to_tsvector('english', full_name || ' ' || professional_bio || ' ' || qualifications
        || ' ' || coalesce(areas_of_expertise, '') || ' ' || languages)
) STORED;
CREATE INDEX idx_tutors_search ON tutor_profiles USING gin(search_document);
CREATE INDEX idx_tutors_name ON tutor_profiles (lower(full_name), id);
CREATE INDEX idx_tutors_rate ON tutor_profiles (hourly_rate_paise, id);
CREATE INDEX idx_tutors_experience ON tutor_profiles (years_experience, id);
