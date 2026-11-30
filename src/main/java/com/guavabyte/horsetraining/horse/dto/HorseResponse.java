package com.guavabyte.horsetraining.horse.dto;

import com.guavabyte.horsetraining.horse.Horse;
import com.guavabyte.horsetraining.horse.HorseSex;

public record HorseResponse(
        Long id,
        String name,
        String breed,
        HorseSex sex,
        String color,
        Integer birthYear,
        String notes
) {
    public static HorseResponse from(Horse horse) {
        return new HorseResponse(
                horse.getId(),
                horse.getName(),
                horse.getBreed(),
                horse.getSex(),
                horse.getColor(),
                horse.getBirthYear(),
                horse.getNotes()
        );
    }
}
