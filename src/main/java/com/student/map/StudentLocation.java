package com.student.map;

/** One row of a map query. The home position is the town, never a street address. */
public interface StudentLocation {
    Integer getId();
    String getName();
    String getCity();
    String getDepartment();
    double getLongitude();
    double getLatitude();
    /** Null when there is no department location to measure from. */
    Double getDistanceMeters();
}
