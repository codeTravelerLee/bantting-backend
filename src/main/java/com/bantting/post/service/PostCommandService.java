package com.bantting.post.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.UuidV7;
import com.bantting.global.json.JsonCodec;
import com.bantting.member.dto.MemberActor;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.dto.CreatePostRequest;
import com.bantting.post.dto.PlaceRequest;
import com.bantting.post.dto.PostDetailsRequest;
import com.bantting.post.dto.RevisionResponse.FieldChange;
import com.bantting.post.dto.UpdatePostRequest;
import com.bantting.post.event.PostActivityEvent;
import com.bantting.post.model.DeliveryPost;
import com.bantting.post.model.GroupbuyPost;
import com.bantting.post.model.MealPost;
import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationRole;
import com.bantting.post.model.ParticipationStatus;
import com.bantting.post.model.Place;
import com.bantting.post.model.Post;
import com.bantting.post.model.PostRevision;
import com.bantting.post.model.SubscriptionPost;
import com.bantting.post.repository.ParticipationRepository;
import com.bantting.post.repository.PostRepository;
import com.bantting.post.repository.PostRevisionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 글 쓰기·수정·취소 */
@Service
@RequiredArgsConstructor
public class PostCommandService {

    /** 핵심 조건이 바뀌면 참여자가 응답할 시간 (TR-08) */
    static final Duration RECONFIRM_WINDOW = Duration.ofHours(1);

    private final PostRepository postRepository;
    private final ParticipationRepository participationRepository;
    private final PostRevisionRepository revisionRepository;
    private final MemberQueryService memberQueryService;
    private final PostImageService imageService;
    private final ApplicationEventPublisher events;
    private final JsonCodec json;
    private final Clock clock;

    @Transactional
    public UUID create(Long authorId, CreatePostRequest request) {
        MemberActor author = memberQueryService.requireCanAct(authorId);
        Instant now = clock.instant();
        PostRules.validateDetails(request.category(), request.details());
        Post post = build(author, request, now);
        PostRules.validateSchedule(post, now);

        if (post.collectsPayment() && memberQueryService.getPaymentMethods(authorId).isEmpty()) {
            throw new BusinessException(ErrorCode.POST_PAYMENT_METHOD_REQUIRED);
        }
        if (post instanceof SubscriptionPost s) {
            PostRules.requireWithinNewHostLimit(author.completedCount(), s.sharePerPerson());
        }
        if (post instanceof GroupbuyPost g) {
            PostRules.requireWithinNewHostLimit(author.completedCount(), g.getUnitPrice());
        }

        postRepository.save(post);
        PostRules.Entry entry = PostRules.normalizeEntry(post, request.hostEntry());
        participationRepository.save(Participation.join(
                post.getId(), authorId, ParticipationRole.HOST, entry.amount(), entry.quantity(), entry.optionId(), now));
        post.addParticipant(entry.amount() == null ? 0 : entry.amount(), entry.quantity() == null ? 0 : entry.quantity());
        imageService.attach(authorId, post.getId(), request.imageKeys());
        return post.getPublicId();
    }

    /**
     * 모집 중에만 수정 (TR-08). 금액·장소·시간 같은 핵심 조건이 바뀌면 다른 참여자에게 재동의를 받고,
     * 기한 안에 응답하지 않으면 자동으로 빠짐 (배치).
     */
    @Transactional
    public void update(Long memberId, UUID publicId, UpdatePostRequest request) {
        Post post = lock(publicId);
        post.requireHost(memberId);
        Instant now = clock.instant();
        post.requireOpen(now);
        PostRules.validateDetails(post.getCategory(), request.details());

        List<FieldChange> changes = new ArrayList<>();
        Place newPlace = toPlace(request.place());
        if (!samePlace(post.getPlace(), newPlace)) {
            changes.add(new FieldChange("place", post.getPlace().name(), newPlace.name()));
        }
        if (!Objects.equals(post.getPaymentDueMinutes(), request.paymentDueMinutes()) && post.collectsPayment()) {
            changes.add(new FieldChange("paymentDueMinutes", str(post.getPaymentDueMinutes()), str(request.paymentDueMinutes())));
        }
        applyDetails(post, request.details(), changes);
        post.editCommon(request.title(), request.body(), newPlace, request.deadlineAt(),
                post.collectsPayment() ? request.paymentDueMinutes() : null);
        PostRules.validateSchedule(post, now);
        // 사진은 핵심 조건이 아니라 재동의 대상이 아님
        if (request.imageKeys() != null) {
            imageService.replace(memberId, post.getId(), request.imageKeys());
        }

        if (!changes.isEmpty()) {
            List<Participation> others = participationRepository
                    .findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED).stream()
                    .filter(p -> !p.isHost())
                    .toList();
            if (!others.isEmpty()) {
                Instant due = min(now.plus(RECONFIRM_WINDOW), post.getDeadlineAt());
                others.forEach(p -> p.requireReconfirm(due));
                revisionRepository.save(PostRevision.of(post.getId(), json.write(changes), due, now));
                events.publishEvent(event(post, PostActivityEvent.Type.EDITED_NEEDS_RECONFIRM, memberId,
                        others.stream().map(Participation::getMemberId).toList(), due));
            }
        }
    }

    @Transactional
    public void cancel(Long memberId, UUID publicId) {
        Post post = lock(publicId);
        post.requireHost(memberId);
        post.cancel(clock.instant());
        events.publishEvent(event(post, PostActivityEvent.Type.CANCELLED, memberId, otherMemberIds(post), null));
    }

    /** 신고 3건 자동 숨김·관리자 숨김 (TR-07). 숨김 글은 피드·지도·검색에서 빠지고 참여자만 볼 수 있음. */
    @Transactional
    public void setHidden(Long postId, boolean hidden) {
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        if (hidden) {
            post.hide(clock.instant());
        } else {
            post.unhide();
        }
    }

    // ---- 내부 ----

    private Post build(MemberActor author, CreatePostRequest r, Instant now) {
        PostDetailsRequest d = r.details();
        Place place = toPlace(r.place());
        UUID id = UuidV7.generate(clock);
        int due = r.paymentDueMinutes() == null ? 0 : r.paymentDueMinutes();
        return switch (r.category()) {
            case DELIVERY -> DeliveryPost.create(id, author.schoolId(), author.campusId(), author.id(), r.title(), r.body(),
                    place, r.deadlineAt(), due, d.storeName(), d.storeKakaoPlaceId(), d.minOrderAmount(), d.deliveryFee());
            case SUBSCRIPTION -> SubscriptionPost.create(id, author.schoolId(), author.campusId(), author.id(), r.title(),
                    r.body(), place, r.deadlineAt(), due, d.serviceName(), d.planName(), d.monthlyPrice(), d.slots());
            case GROUPBUY -> GroupbuyPost.create(id, author.schoolId(), author.campusId(), author.id(), r.title(), r.body(),
                    place, r.deadlineAt(), due, d.kind(), d.productName(), d.productUrl(), d.unitPrice(),
                    d.targetQuantity(), d.options() == null ? List.of() : d.options().stream().map(String::strip).distinct().toList());
            case MEAL -> {
                boolean sameGender = Boolean.TRUE.equals(d.sameGenderOnly());
                if (sameGender && author.gender() == null) {
                    throw new BusinessException(ErrorCode.GENDER_CONSENT_REQUIRED, "같은 성별만 모으려면 내 정보에서 성별을 먼저 설정해 주세요.");
                }
                yield MealPost.create(id, author.schoolId(), author.campusId(), author.id(), r.title(), r.body(), place,
                        r.deadlineAt(), d.menu(), d.restaurantKakaoPlaceId(), d.mealAt(), d.maxPeople(), sameGender,
                        author.gender());
            }
        };
    }

    private void applyDetails(Post post, PostDetailsRequest d, List<FieldChange> changes) {
        switch (post) {
            case DeliveryPost p -> {
                track(changes, "deliveryFee", p.getDeliveryFee(), d.deliveryFee());
                track(changes, "minOrderAmount", p.getMinOrderAmount(), d.minOrderAmount());
                p.edit(d.storeName(), d.storeKakaoPlaceId(), d.minOrderAmount(), d.deliveryFee());
            }
            case SubscriptionPost p -> {
                if (d.slots() < p.getParticipantCount()) {
                    throw new BusinessException(ErrorCode.POST_DETAILS_INVALID, "지금 인원보다 적게 줄일 수 없어요.");
                }
                track(changes, "monthlyPrice", p.getMonthlyPrice(), d.monthlyPrice());
                track(changes, "slots", p.getSlots(), d.slots());
                p.edit(d.serviceName(), d.planName(), d.monthlyPrice(), d.slots());
            }
            case GroupbuyPost p -> {
                track(changes, "unitPrice", p.getUnitPrice(), d.unitPrice());
                p.edit(d.productName(), d.productUrl(), d.unitPrice(), d.targetQuantity());
            }
            case MealPost p -> {
                if (d.maxPeople() < p.getParticipantCount()) {
                    throw new BusinessException(ErrorCode.POST_DETAILS_INVALID, "지금 인원보다 적게 줄일 수 없어요.");
                }
                track(changes, "mealAt", p.getMealAt(), d.mealAt());
                p.edit(d.menu(), d.restaurantKakaoPlaceId(), d.mealAt(), d.maxPeople());
            }
            default -> throw new IllegalStateException();
        }
    }

    private static void track(List<FieldChange> changes, String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            changes.add(new FieldChange(field, str(before), str(after)));
        }
    }

    private Post lock(UUID publicId) {
        return postRepository.findForUpdate(publicId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
    }

    private List<Long> otherMemberIds(Post post) {
        return participationRepository.findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED).stream()
                .filter(p -> !p.isHost())
                .map(Participation::getMemberId)
                .toList();
    }

    static PostActivityEvent event(Post post, PostActivityEvent.Type type, Long actorId, List<Long> recipients, Instant dueAt) {
        return new PostActivityEvent(type, post.getId(), post.getPublicId(), post.getTitle(), post.getAuthorId(), actorId,
                recipients, dueAt);
    }

    static Place toPlace(PlaceRequest p) {
        return new Place(p.name().strip(), p.lat().setScale(6, java.math.RoundingMode.HALF_UP),
                p.lng().setScale(6, java.math.RoundingMode.HALF_UP), p.source(), p.meetingPlaceId(), p.kakaoPlaceId());
    }

    private static boolean samePlace(Place a, Place b) {
        return a.name().equals(b.name()) && a.lat().compareTo(b.lat()) == 0 && a.lng().compareTo(b.lng()) == 0;
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static String str(Object value) {
        return value == null ? "-" : value.toString();
    }
}
