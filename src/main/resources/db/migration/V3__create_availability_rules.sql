CREATE TABLE availability_schedules (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    resource_id UUID NOT NULL,
    zone_id VARCHAR(64) NOT NULL CHECK (BTRIM(zone_id) <> ''),
    CONSTRAINT uq_availability_schedules_tenant_resource UNIQUE (tenant_id, resource_id),
    CONSTRAINT fk_availability_schedule_resource
        FOREIGN KEY (tenant_id, resource_id)
        REFERENCES bookable_resources (tenant_id, id)
        ON DELETE CASCADE
);

CREATE TABLE weekly_availability_windows (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    resource_id UUID NOT NULL,
    day_of_week VARCHAR(9) NOT NULL CHECK (day_of_week IN (
        'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY',
        'FRIDAY', 'SATURDAY', 'SUNDAY')),
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    CONSTRAINT ck_weekly_availability_window_order CHECK (start_time < end_time),
    CONSTRAINT fk_weekly_window_schedule
        FOREIGN KEY (tenant_id, resource_id)
        REFERENCES availability_schedules (tenant_id, resource_id)
        ON DELETE CASCADE,
    CONSTRAINT uq_weekly_window_start UNIQUE (tenant_id, resource_id, day_of_week, start_time)
);

CREATE INDEX idx_weekly_windows_schedule_day
    ON weekly_availability_windows (tenant_id, resource_id, day_of_week, start_time);

CREATE TABLE availability_date_exceptions (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    resource_id UUID NOT NULL,
    exception_date DATE NOT NULL,
    CONSTRAINT uq_availability_exception_date
        UNIQUE (tenant_id, resource_id, exception_date),
    CONSTRAINT fk_availability_exception_schedule
        FOREIGN KEY (tenant_id, resource_id)
        REFERENCES availability_schedules (tenant_id, resource_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_availability_exceptions_schedule_date
    ON availability_date_exceptions (tenant_id, resource_id, exception_date);

CREATE TABLE exception_availability_windows (
    id UUID PRIMARY KEY,
    exception_id UUID NOT NULL REFERENCES availability_date_exceptions (id) ON DELETE CASCADE,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    CONSTRAINT ck_exception_availability_window_order CHECK (start_time < end_time),
    CONSTRAINT uq_exception_window_start UNIQUE (exception_id, start_time)
);

CREATE INDEX idx_exception_windows_exception_start
    ON exception_availability_windows (exception_id, start_time);
