CREATE TABLE IF NOT EXISTS person (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS schedule (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('CONTINUOUS', 'SPLIT', 'SHIFT', 'GUARD')),
    days TEXT NOT NULL,
    post TEXT
);
CREATE TABLE IF NOT EXISTS schedule_part (
    schedule_id INTEGER NOT NULL REFERENCES schedule(id),
    position INTEGER NOT NULL,
    starts_at TEXT NOT NULL,
    ends_at TEXT NOT NULL,
    PRIMARY KEY (schedule_id, position)
);
CREATE TABLE IF NOT EXISTS assignment (
    id INTEGER PRIMARY KEY,
    person_id INTEGER NOT NULL REFERENCES person(id),
    schedule_id INTEGER NOT NULL REFERENCES schedule(id),
    starts_on TEXT NOT NULL,
    ends_on TEXT NOT NULL,
    CHECK (starts_on <= ends_on)
);
CREATE TABLE IF NOT EXISTS calendar_exception (
    person_id INTEGER NOT NULL REFERENCES person(id),
    work_date TEXT NOT NULL,
    schedule_id INTEGER REFERENCES schedule(id),
    reason TEXT NOT NULL,
    PRIMARY KEY (person_id, work_date)
);
CREATE TABLE IF NOT EXISTS punch (
    id INTEGER PRIMARY KEY,
    person_id INTEGER NOT NULL REFERENCES person(id),
    type TEXT NOT NULL CHECK (type IN ('IN','OUT')),
    happened_at TEXT NOT NULL,
    work_date TEXT NOT NULL,
    origin TEXT NOT NULL,
    UNIQUE (person_id, happened_at)
);
CREATE INDEX IF NOT EXISTS punch_person_date ON punch (person_id, work_date);
CREATE INDEX IF NOT EXISTS punch_work_date ON punch (work_date);
CREATE TABLE IF NOT EXISTS audit_event (
    id INTEGER PRIMARY KEY,
    happened_at TEXT NOT NULL,
    action TEXT NOT NULL,
    subject TEXT NOT NULL,
    detail TEXT NOT NULL
);
