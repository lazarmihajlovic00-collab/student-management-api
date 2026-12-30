-- Fictional departments and students for trying out /map.html. Not a migration: run it by hand.
-- Town coordinates are approximate, in longitude/latitude order.
INSERT INTO departments (code, name, created_at, location) VALUES
    ('DEMO-BG', 'Demo Department Belgrade', now(), ST_SetSRID(ST_MakePoint(20.476, 44.773), 4326)),
    ('DEMO-NS', 'Demo Department Novi Sad', now(), ST_SetSRID(ST_MakePoint(19.851, 45.246), 4326));

INSERT INTO students (name, email, age, status, enrollment_date, created_at, department_id, home_city, home_location)
SELECT v.name, v.email, 20, 'ACTIVE', current_date, now(), d.id, v.city, ST_SetSRID(ST_MakePoint(v.lon, v.lat), 4326)
FROM (VALUES
    ('Demo Student 01', 'demo01@example.com', 'DEMO-BG', 'Smederevo',  20.93, 44.66),
    ('Demo Student 02', 'demo02@example.com', 'DEMO-BG', 'Smederevo',  20.93, 44.66),
    ('Demo Student 03', 'demo03@example.com', 'DEMO-BG', 'Pančevo',    20.64, 44.87),
    ('Demo Student 04', 'demo04@example.com', 'DEMO-BG', 'Kragujevac', 20.91, 44.01),
    ('Demo Student 05', 'demo05@example.com', 'DEMO-BG', 'Valjevo',    19.89, 44.27),
    ('Demo Student 06', 'demo06@example.com', 'DEMO-BG', 'Užice',      19.85, 43.86),
    ('Demo Student 07', 'demo07@example.com', 'DEMO-BG', 'Niš',        21.90, 43.32),
    ('Demo Student 08', 'demo08@example.com', 'DEMO-NS', 'Novi Sad',   19.84, 45.25),
    ('Demo Student 09', 'demo09@example.com', 'DEMO-NS', 'Subotica',   19.67, 46.10),
    ('Demo Student 10', 'demo10@example.com', 'DEMO-NS', 'Zrenjanin',  20.39, 45.38),
    ('Demo Student 11', 'demo11@example.com', 'DEMO-NS', 'Sombor',     19.11, 45.77),
    ('Demo Student 12', 'demo12@example.com', 'DEMO-NS', 'Smederevo',  20.93, 44.66)
) AS v (name, email, department_code, city, lon, lat)
JOIN departments d ON d.code = v.department_code;
