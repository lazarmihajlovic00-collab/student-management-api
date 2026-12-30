package com.student.map;

import com.student.department.Department;
import com.student.department.DepartmentRepository;
import com.student.exception.DepartmentLocationMissingException;
import com.student.exception.DepartmentNotFoundException;
import com.student.exception.InvalidMapAreaException;
import com.student.exception.StudentNotFoundException;
import com.student.map.FeatureCollection.Feature;
import com.student.student.Student;
import com.student.student.StudentRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class MapService {

    /** WGS 84: plain longitude/latitude in degrees. */
    private static final int SRID = 4326;
    private static final int MAX_AREA_POINTS = 1000;

    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), SRID);

    private final StudentMapRepository mapRepository;
    private final StudentRepository studentRepository;
    private final DepartmentRepository departmentRepository;

    public MapService(StudentMapRepository mapRepository, StudentRepository studentRepository,
                      DepartmentRepository departmentRepository) {
        this.mapRepository = mapRepository;
        this.studentRepository = studentRepository;
        this.departmentRepository = departmentRepository;
    }

    /**
     * Stores the student's home town. Coordinates are rounded to two decimals (about 1 km),
     * so a street address never reaches the database even if the client sends one.
     */
    public void setHomeLocation(Integer studentId, HomeLocationRequest request) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException("Student with id " + studentId + " not found"));

        student.setHomeCity(request.city().trim());
        student.setHomeLocation(point(
                roundToTwoDecimals(request.location().longitude()),
                roundToTwoDecimals(request.location().latitude())));
    }

    public void setDepartmentLocation(Integer departmentId, LocationRequest request) {
        findDepartment(departmentId).setLocation(point(request.longitude(), request.latitude()));
    }

    @Transactional(readOnly = true)
    public FeatureCollection getDepartments() {
        return new FeatureCollection(mapRepository.findDepartments().stream()
                .map(d -> new Feature(d.getId(), d.getLongitude(), d.getLatitude(),
                        Map.of("code", d.getCode(), "name", d.getName())))
                .toList());
    }

    @Transactional(readOnly = true)
    public FeatureCollection getStudents() {
        return toFeatures(mapRepository.findStudents());
    }

    @Transactional(readOnly = true)
    public FeatureCollection getStudentsNear(Integer departmentId, double radiusKm) {
        if (findDepartment(departmentId).getLocation() == null) {
            throw new DepartmentLocationMissingException("Department with id " + departmentId + " has no location set");
        }
        return toFeatures(mapRepository.findStudentsNear(departmentId, radiusKm * 1000));
    }

    @Transactional(readOnly = true)
    public FeatureCollection getStudentsInArea(PolygonRequest request) {
        return toFeatures(mapRepository.findStudentsInArea(toPolygon(request).toText()));
    }

    private Department findDepartment(Integer id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new DepartmentNotFoundException("Department with id " + id + " not found"));
    }

    /** JTS uses x/y order, so longitude comes first. */
    private Point point(double longitude, double latitude) {
        return geometryFactory.createPoint(new Coordinate(longitude, latitude));
    }

    private static double roundToTwoDecimals(double value) {
        return Math.round(value * 100) / 100.0;
    }

    /** Checks the drawn shape in Java, so a bad polygon is a 400 and not a database error. */
    private Polygon toPolygon(PolygonRequest request) {
        List<List<List<Double>>> rings = request.coordinates();
        if (rings.size() != 1 || rings.get(0) == null) {
            throw new InvalidMapAreaException("Area must be a polygon with exactly one ring");
        }

        List<List<Double>> positions = rings.get(0);
        if (positions.size() < 4 || positions.size() > MAX_AREA_POINTS) {
            throw new InvalidMapAreaException("Area must have between 4 and " + MAX_AREA_POINTS + " positions");
        }

        Coordinate[] coordinates = positions.stream().map(MapService::toCoordinate).toArray(Coordinate[]::new);
        if (!coordinates[0].equals2D(coordinates[coordinates.length - 1])) {
            throw new InvalidMapAreaException("Area is not closed: first and last position must be equal");
        }

        LinearRing ring = geometryFactory.createLinearRing(coordinates);
        Polygon polygon = geometryFactory.createPolygon(ring);
        if (!polygon.isValid()) {
            throw new InvalidMapAreaException("Area is not valid: its edges must not cross");
        }
        return polygon;
    }

    private static Coordinate toCoordinate(List<Double> position) {
        if (position == null || position.size() < 2 || position.get(0) == null || position.get(1) == null
                || Math.abs(position.get(0)) > 180 || Math.abs(position.get(1)) > 90) {
            throw new InvalidMapAreaException("Every position must be [longitude, latitude] in degrees");
        }
        return new Coordinate(position.get(0), position.get(1));
    }

    private static FeatureCollection toFeatures(List<StudentLocation> students) {
        return new FeatureCollection(students.stream().map(MapService::toFeature).toList());
    }

    private static Feature toFeature(StudentLocation student) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("name", student.getName());
        properties.put("city", student.getCity());
        properties.put("department", student.getDepartment());
        properties.put("distanceKm", student.getDistanceMeters() == null
                ? null : Math.round(student.getDistanceMeters() / 100) / 10.0);
        return new Feature(student.getId(), student.getLongitude(), student.getLatitude(), properties);
    }
}
