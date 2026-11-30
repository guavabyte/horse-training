package com.guavabyte.horsetraining.stay.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record EndStayRequest(
        @NotNull @PastOrPresent LocalDate departureDate
) {
}