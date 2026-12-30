package com.student.map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record HomeLocationRequest(
        @NotBlank(message = "Mesto stanovanja je obavezno")
        @Size(max = 100, message = "Mesto stanovanja može imati najviše 100 karaktera")
        String city,

        @NotNull(message = "Lokacija je obavezna")
        @Valid
        LocationRequest location
) {
}
