package com.bantting.content.controller;

import com.bantting.content.dto.BannerResponse;
import com.bantting.content.dto.PartnerStoreResponse;
import com.bantting.content.service.ContentService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ContentController {

    private final ContentService contentService;

    @GetMapping("/api/v1/banners")
    public List<BannerResponse> banners() {
        return contentService.banners();
    }

    @GetMapping("/api/v1/partner-stores")
    public List<PartnerStoreResponse> partnerStores() {
        return contentService.partnerStores();
    }
}
