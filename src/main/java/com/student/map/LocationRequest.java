package com.student.map;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record LocationRequest(
        @NotNull(message = "Geografska širina je obavezna")
        @DecimalMin(value = "-90", message = "Geografska širina mora biti između -90 i 90")
        @DecimalMax(value = "90", message = "Geografska širina mora biti između -90 i 90")
        Double latitude,

        @NotNull(message = "Geografska dužina je obavezna")
        @DecimalMin(value = "-180", message = "Geografska dužina mora biti između -180 i 180")
        @DecimalMax(value = "180", message = "Geografska dužina mora biti između -180 i 180")
        Double longitude
) {
}
