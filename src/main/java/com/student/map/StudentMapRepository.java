package com.student.map;

import com.student.student.Student;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Spatial queries, written in SQL because they rely on PostGIS functions.
 * ST_X is longitude and ST_Y is latitude. Casting to geography makes PostGIS
 * measure in metres on the Earth's surface instead of in degrees.
 */
public interface StudentMapRepository extends Repository<Student, Integer> {

    @Query(nativeQuery = true, value = """
            SELECT d.id AS id, d.code AS code, d.name AS name,
                   ST_X(d.location) AS longitude, ST_Y(d.location) AS latitude
            FROM departments d
            WHERE d.location IS NOT NULL AND d.deleted = FALSE
            ORDER BY d.id
            """)
    List<DepartmentLocation> findDepartments();

    /** Every student with a known town; distance is to the student's own department. */
    @Query(nativeQuery = true, value = """
            SELECT s.id AS id, s.name AS name, s.home_city AS city, d.name AS department,
                   ST_X(s.home_location) AS longitude, ST_Y(s.home_location) AS latitude,
                   ST_Distance(CAST(s.home_location AS geography), CAST(d.location AS geography)) AS distanceMeters
            FROM students s
            LEFT JOIN departments d ON d.id = s.department_id AND d.deleted = FALSE
            WHERE s.home_location IS NOT NULL AND s.deleted = FALSE
            ORDER BY distanceMeters DESC NULLS LAST, s.id
            """)
    List<StudentLocation> findStudents();

    /** Students of any department who live within the radius; distance is to the given department. */
    @Query(nativeQuery = true, value = """
            SELECT s.id AS id, s.name AS name, s.home_city AS city, d.name AS department,
                   ST_X(s.home_location) AS longitude, ST_Y(s.home_location) AS latitude,
                   ST_Distance(CAST(s.home_location AS geography), CAST(origin.location AS geography)) AS distanceMeters
            FROM departments origin
            JOIN students s ON ST_DWithin(CAST(s.home_location AS geography),
                                          CAST(origin.location AS geography), :radiusMeters)
            LEFT JOIN departments d ON d.id = s.department_id AND d.deleted = FALSE
            WHERE origin.id = :departmentId AND s.deleted = FALSE
            ORDER BY distanceMeters, s.id
            """)
    List<StudentLocation> findStudentsNear(@Param("departmentId") Integer departmentId,
                                           @Param("radiusMeters") double radiusMeters);

    /** Students inside a polygon given as WKT; distance is to the student's own department. */
    @Query(nativeQuery = true, value = """
            SELECT s.id AS id, s.name AS name, s.home_city AS city, d.name AS department,
                   ST_X(s.home_location) AS longitude, ST_Y(s.home_location) AS latitude,
                   ST_Distance(CAST(s.home_location AS geography), CAST(d.location AS geography)) AS distanceMeters
            FROM students s
            LEFT JOIN departments d ON d.id = s.department_id AND d.deleted = FALSE
            WHERE ST_Covers(ST_GeomFromText(:areaWkt, 4326), s.home_location) AND s.deleted = FALSE
            ORDER BY distanceMeters DESC NULLS LAST, s.id
            """)
    List<StudentLocation> findStudentsInArea(@Param("areaWkt") String areaWkt);
}
