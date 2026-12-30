-- 4326 = WGS 84, the longitude/latitude system used by GPS and GeoJSON.
ALTER TABLE departments ADD COLUMN location GEOMETRY(POINT, 4326);

ALTER TABLE students ADD COLUMN home_city VARCHAR(100);
ALTER TABLE students ADD COLUMN home_location GEOMETRY(POINT, 4326);
