package com.student.map;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/** GeoJSON Polygon geometry: a list of rings, each ring a list of [longitude, latitude] positions. */
public record PolygonRequest(
        @NotNull(message = "Tip geometrije je obavezan")
        @Pattern(regexp = "Polygon", message = "Podržan je samo tip Polygon")
        String type,

        @NotNull(message = "Koordinate su obavezne")
        List<List<List<Double>>> coordinates
) {
}
