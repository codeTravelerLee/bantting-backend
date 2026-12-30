package com.bantting.post.dto;

import com.bantting.post.model.Place;
import com.bantting.post.model.PlaceSource;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public record PlaceResponse(String name, BigDecimal lat, BigDecimal lng, PlaceSource source, @Nullable String kakaoPlaceId) {

    public static PlaceResponse from(Place place) {
        return new PlaceResponse(place.name(), place.lat(), place.lng(), place.source(), place.kakaoPlaceId());
    }
}
