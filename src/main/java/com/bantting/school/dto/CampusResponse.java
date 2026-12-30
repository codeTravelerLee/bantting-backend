package com.bantting.school.dto;

import com.bantting.school.model.Campus;
import java.math.BigDecimal;
import java.util.List;

public record CampusResponse(
        String code,
        String name,
        String shortName,
        BigDecimal centerLat,
        BigDecimal centerLng,
        List<MeetingPlaceResponse> meetingPlaces) {

    public static CampusResponse of(Campus campus, List<MeetingPlaceResponse> meetingPlaces) {
        return new CampusResponse(
                campus.getCode(),
                campus.getName(),
                campus.getShortName(),
                campus.getCenterLat(),
                campus.getCenterLng(),
                meetingPlaces);
    }
}
