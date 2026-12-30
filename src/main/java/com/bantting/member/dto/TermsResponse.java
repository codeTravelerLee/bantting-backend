package com.bantting.member.dto;

import com.bantting.member.model.Terms;
import com.bantting.member.model.TermsType;

public record TermsResponse(Long id, TermsType type, String version, String contentUrl, boolean required) {

    public static TermsResponse from(Terms terms) {
        return new TermsResponse(
                terms.getId(), terms.getType(), terms.getVersion(), terms.getContentUrl(), terms.isRequired());
    }
}
