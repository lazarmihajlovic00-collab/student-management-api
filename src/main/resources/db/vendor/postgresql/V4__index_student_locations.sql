-- Used by the "drawn area" query (ST_Covers on geometry).
CREATE INDEX idx_students_home_location ON students USING GIST (home_location);

-- Used by the radius query (ST_DWithin on geography, which measures in metres).
-- The expression must match the one in StudentMapRepository, otherwise the index is ignored.
CREATE INDEX idx_students_home_location_geography ON students USING GIST (CAST(home_location AS geography));
