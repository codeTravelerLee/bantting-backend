package com.bantting.content.service;

import com.bantting.content.dto.BannerResponse;
import com.bantting.content.dto.PartnerStoreResponse;
import com.bantting.content.repository.BannerRepository;
import com.bantting.content.repository.PartnerStoreRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentService {

    private final BannerRepository bannerRepository;
    private final PartnerStoreRepository partnerStoreRepository;
    private final Clock clock;
    private final String assetBaseUrl;

    public ContentService(
            BannerRepository bannerRepository, PartnerStoreRepository partnerStoreRepository, Clock clock,
            @Value("${bantting.asset-base-url:http://localhost:9000/bantting-local/public}") String assetBaseUrl) {
        this.bannerRepository = bannerRepository;
        this.partnerStoreRepository = partnerStoreRepository;
        this.clock = clock;
        this.assetBaseUrl = assetBaseUrl;
    }

    public List<BannerResponse> banners() {
        return bannerRepository.findLive(clock.instant()).stream()
                .map(b -> new BannerResponse(b.getId(), b.getTitle(), assetBaseUrl + "/" + b.getImageObjectKey(), b.getLinkUrl()))
                .toList();
    }

    public List<PartnerStoreResponse> partnerStores() {
        return partnerStoreRepository.findLive(clock.instant()).stream()
                .map(p -> new PartnerStoreResponse(p.getId(), p.getName(), p.getKakaoPlaceId(), p.getBenefitText()))
                .toList();
    }
}
