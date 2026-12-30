package com.bantting.post.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.redis.RedisKeys;
import com.bantting.global.storage.ObjectStorage;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.model.PostImage;
import com.bantting.post.repository.PostImageRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

class PostImageServiceTest {

    static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");
    static final String KEY = "posts/2026/12/new.jpg";

    final PostImageRepository images = mock(PostImageRepository.class);
    final ObjectStorage storage = mock(ObjectStorage.class);
    final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    final ValueOperations<String, String> values = mock(ValueOperations.class);
    @SuppressWarnings("unchecked")
    final ZSetOperations<String, String> zset = mock(ZSetOperations.class);
    final PostImageService service = new PostImageService(images, mock(MemberQueryService.class), storage, redis,
            new RedisKeys("test"), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        given(redis.opsForValue()).willReturn(values);
        given(redis.opsForZSet()).willReturn(zset);
        given(images.findByPostIdAndDeletedAtIsNullOrderBySortOrder(10L)).willReturn(List.of());
    }

    @Test
    void 내가_올린_키이고_파일이_있으면_붙는다() {
        given(values.get("test:upload:post-image:pending:" + KEY)).willReturn("1|image/jpeg|800|600");
        given(storage.head(KEY)).willReturn(Optional.of(new ObjectStorage.ObjectInfo(120_000, "image/jpeg")));

        service.attach(1L, 10L, List.of(KEY));

        ArgumentCaptor<PostImage> saved = ArgumentCaptor.forClass(PostImage.class);
        verify(images).save(saved.capture());
        assertThat(saved.getValue().getWidth()).isEqualTo(800);
        verify(redis).delete("test:upload:post-image:pending:" + KEY);
    }

    @Test
    void 남이_올린_키는_못_쓴다() {
        given(values.get("test:upload:post-image:pending:" + KEY)).willReturn("2|image/jpeg|800|600");

        assertThatThrownBy(() -> service.attach(1L, 10L, List.of(KEY)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.POST_IMAGE_INVALID));
        verify(images, never()).save(any());
    }

    @Test
    void 업로드_주소만_받고_파일을_안_올렸으면_거절() {
        given(values.get("test:upload:post-image:pending:" + KEY)).willReturn("1|image/jpeg|800|600");
        given(storage.head(KEY)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.attach(1L, 10L, List.of(KEY))).isInstanceOf(BusinessException.class);
    }

    @Test
    void 서명_후_다른_큰_파일로_바꿔치기하면_거절() {
        given(values.get("test:upload:post-image:pending:" + KEY)).willReturn("1|image/jpeg|800|600");
        given(storage.head(KEY)).willReturn(Optional.of(new ObjectStorage.ObjectInfo(50L * 1024 * 1024, "image/jpeg")));

        assertThatThrownBy(() -> service.attach(1L, 10L, List.of(KEY))).isInstanceOf(BusinessException.class);
    }

    @Test
    void 여섯_장은_안_된다() {
        assertThatThrownBy(() -> service.attach(1L, 10L, List.of("a", "b", "c", "d", "e", "f")))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.POST_IMAGE_TOO_MANY));
    }

    @Test
    void 수정하면_빠진_사진은_지우고_남은_사진은_순서만_바꾼다() {
        PostImage first = PostImage.of(10L, "posts/a.jpg", 1, 1, 0, NOW);
        PostImage second = PostImage.of(10L, "posts/b.jpg", 1, 1, 1, NOW);
        given(images.findByPostIdAndDeletedAtIsNullOrderBySortOrder(10L)).willReturn(List.of(first, second));

        service.replace(1L, 10L, List.of("posts/b.jpg"));

        assertThat(second.getSortOrder()).isZero();
        assertThat(first.getDeletedAt()).isEqualTo(NOW);
        assertThat(second.getDeletedAt()).isNull();
        verify(storage, never()).head(any());
    }
}
