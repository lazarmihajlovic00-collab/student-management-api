package com.student.map;

import java.util.List;
import java.util.Map;

/** GeoJSON (RFC 7946), the format OpenLayers, QGIS and other GIS tools read directly. */
public record FeatureCollection(String type, List<Feature> features) {

    public FeatureCollection(List<Feature> features) {
        this("FeatureCollection", features);
    }

    public record Feature(String type, Integer id, PointGeometry geometry, Map<String, Object> properties) {

        public Feature(Integer id, double longitude, double latitude, Map<String, Object> properties) {
            this("Feature", id, new PointGeometry("Point", List.of(longitude, latitude)), properties);
        }
    }

    /** Coordinates are in GeoJSON order: longitude first, then latitude. */
    public record PointGeometry(String type, List<Double> coordinates) {
    }
}
