ALTER TABLE tenant_work_policies
    ADD COLUMN geofence_enabled BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE office_locations
    ADD COLUMN geofence_enabled BOOLEAN NOT NULL DEFAULT TRUE;
