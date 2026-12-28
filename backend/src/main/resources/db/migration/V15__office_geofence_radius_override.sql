ALTER TABLE office_locations
    ADD COLUMN geofence_radius_override BOOLEAN NOT NULL DEFAULT FALSE;
