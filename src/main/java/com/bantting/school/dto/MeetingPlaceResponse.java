package com.bantting.school.dto;

import com.bantting.school.model.MeetingPlace;
import java.math.BigDecimal;

public record MeetingPlaceResponse(Long id, String name, BigDecimal lat, BigDecimal lng) {

    public static MeetingPlaceResponse from(MeetingPlace place) {
        return new MeetingPlaceResponse(place.getId(), place.getName(), place.getLat(), place.getLng());
    }
}
