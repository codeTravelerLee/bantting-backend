package com.bantting.member.service;

import com.bantting.member.dto.TermsResponse;
import com.bantting.member.model.Terms;
import com.bantting.member.model.TermsType;
import com.bantting.member.repository.TermsRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TermsService {

    private final TermsRepository termsRepository;
    private final Clock clock;

    /** 종류마다 지금 시행 중인 최신 버전 하나씩. */
    public List<TermsResponse> getCurrentTerms() {
        return currentTerms().values().stream()
                .sorted(Comparator.comparing(Terms::getType))
                .map(TermsResponse::from)
                .toList();
    }

    Map<TermsType, Terms> currentTerms() {
        BinaryOperator<Terms> latest = (a, b) -> a.getEffectiveAt().isAfter(b.getEffectiveAt()) ? a : b;
        return termsRepository.findByEffectiveAtLessThanEqual(clock.instant()).stream()
                .collect(Collectors.toMap(Terms::getType, t -> t, latest));
    }
}
