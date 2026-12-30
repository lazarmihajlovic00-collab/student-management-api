package com.student.map;

import com.student.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MapController {

    private final MapService mapService;

    public MapController(MapService mapService) {
        this.mapService = mapService;
    }

    @PutMapping("/api/students/{id}/home-location")
    public ResponseEntity<ApiResponse<Void>> setHomeLocation(@PathVariable Integer id,
                                                             @Valid @RequestBody HomeLocationRequest request) {
        mapService.setHomeLocation(id, request);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PutMapping("/api/departments/{id}/location")
    public ResponseEntity<ApiResponse<Void>> setDepartmentLocation(@PathVariable Integer id,
                                                                   @Valid @RequestBody LocationRequest request) {
        mapService.setDepartmentLocation(id, request);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @GetMapping("/api/map/departments")
    public ResponseEntity<ApiResponse<FeatureCollection>> getDepartments() {
        return ResponseEntity.ok(ApiResponse.ok(mapService.getDepartments()));
    }

    @GetMapping("/api/map/students")
    public ResponseEntity<ApiResponse<FeatureCollection>> getStudents() {
        return ResponseEntity.ok(ApiResponse.ok(mapService.getStudents()));
    }

    @GetMapping("/api/map/students/near")
    public ResponseEntity<ApiResponse<FeatureCollection>> getStudentsNear(
            @RequestParam Integer departmentId,
            @RequestParam @DecimalMin("0.1") @DecimalMax("1000") Double radiusKm) {
        return ResponseEntity.ok(ApiResponse.ok(mapService.getStudentsNear(departmentId, radiusKm)));
    }

    /** POST because the drawn polygon travels in the request body; nothing is stored. */
    @PostMapping("/api/map/students/in-area")
    public ResponseEntity<ApiResponse<FeatureCollection>> getStudentsInArea(@Valid @RequestBody PolygonRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(mapService.getStudentsInArea(request)));
    }
}
