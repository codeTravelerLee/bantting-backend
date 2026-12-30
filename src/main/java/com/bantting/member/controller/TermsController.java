package com.bantting.member.controller;

import com.bantting.member.dto.TermsResponse;
import com.bantting.member.service.TermsService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TermsController {

    private final TermsService termsService;

    @GetMapping("/api/v1/terms")
    public List<TermsResponse> getCurrentTerms() {
        return termsService.getCurrentTerms();
    }
}
