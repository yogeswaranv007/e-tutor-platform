CREATE TABLE subjects (
    id          UUID PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_subjects_name_lower ON subjects (LOWER(name));
CREATE UNIQUE INDEX uq_subjects_slug_lower ON subjects (LOWER(slug));

CREATE TABLE student_profiles (
    id                   UUID PRIMARY KEY,
    user_id              UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    full_name            VARCHAR(120) NOT NULL,
    avatar_url           VARCHAR(500),
    academic_level       VARCHAR(100),
    learning_interests   VARCHAR(1000),
    learning_preferences VARCHAR(1000),
    timezone             VARCHAR(60) NOT NULL DEFAULT 'UTC',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE tutor_profiles (
    id                UUID PRIMARY KEY,
    user_id           UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    full_name         VARCHAR(120) NOT NULL,
    avatar_url        VARCHAR(500),
    professional_bio  VARCHAR(3000) NOT NULL,
    qualifications    VARCHAR(2000) NOT NULL,
    years_experience  INTEGER NOT NULL CHECK (years_experience BETWEEN 0 AND 80),
    areas_of_expertise VARCHAR(1500),
    languages         VARCHAR(500) NOT NULL,
    hourly_rate_paise INTEGER NOT NULL CHECK (hourly_rate_paise BETWEEN 100 AND 10000000),
    timezone          VARCHAR(60) NOT NULL DEFAULT 'UTC',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE student_preferred_subjects (
    student_profile_id UUID NOT NULL REFERENCES student_profiles (id) ON DELETE CASCADE,
    subject_id         UUID NOT NULL REFERENCES subjects (id),
    PRIMARY KEY (student_profile_id, subject_id)
);

CREATE TABLE tutor_subjects (
    tutor_profile_id UUID NOT NULL REFERENCES tutor_profiles (id) ON DELETE CASCADE,
    subject_id       UUID NOT NULL REFERENCES subjects (id),
    PRIMARY KEY (tutor_profile_id, subject_id)
);

CREATE INDEX idx_student_preferred_subjects_subject ON student_preferred_subjects (subject_id);
CREATE INDEX idx_tutor_subjects_subject ON tutor_subjects (subject_id);

INSERT INTO subjects (id, name, slug, description) VALUES
    ('10000000-0000-0000-0000-000000000001', 'Mathematics', 'mathematics', 'Mathematics from foundational topics through advanced study'),
    ('10000000-0000-0000-0000-000000000002', 'Physics', 'physics', 'Physics concepts, problem solving, and exam preparation'),
    ('10000000-0000-0000-0000-000000000003', 'Chemistry', 'chemistry', 'Organic, inorganic, and physical chemistry'),
    ('10000000-0000-0000-0000-000000000004', 'English', 'english', 'English language, writing, and literature'),
    ('10000000-0000-0000-0000-000000000005', 'Computer Science', 'computer-science', 'Programming, algorithms, and computer science foundations');
