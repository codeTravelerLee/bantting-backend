package com.bantting.auth.model;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.Hashes;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * 정규화된 학교 메일 (값 객체). 공백 제거 + 소문자. 같은 사람이 대소문자만 바꿔 두 번 가입하는 걸 막음.
 * 저장 테이블이 없는 auth 기능의 model은 이런 값 객체를 둠.
 */
public record SchoolEmail(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[a-z0-9._%+-]{1,64}@[a-z0-9.-]+\\.[a-z]{2,}$");

    public static SchoolEmail of(String raw) {
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !FORMAT.matcher(normalized).matches()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "메일 주소 형식이 올바르지 않아요.");
        }
        return new SchoolEmail(normalized);
    }

    public String domain() {
        return value.substring(value.indexOf('@') + 1);
    }

    /**
     * @ 앞부분에서 +태그를 뗀 것. 구글 워크스페이스(g.skku.edu)는 {@code id+아무거나@}도 같은 메일함으로 배달해서,
     * 떼지 않으면 한 사람이 메일함 하나로 계정을 여러 개 만들 수 있음.
     */
    public String localPart() {
        String local = value.substring(0, value.indexOf('@'));
        int plus = local.indexOf('+');
        return plus >= 0 ? local.substring(0, plus) : local;
    }

    /**
     * 학교 안에서 한 사람을 가리키는 키. 같은 그룹 도메인끼리는 @ 앞부분만 비교함.
     * 예: 그룹 skku → {@code skku:hong} (hong@skku.edu, hong@g.skku.edu, hong+x@g.skku.edu 모두 같음)
     */
    public String accountKey(@Nullable String localPartGroup) {
        return localPartGroup != null ? localPartGroup + ":" + localPart() : localPart() + "@" + domain();
    }

    /** 다른 주소로 이미 가입한 사람에게 보여줄 때: hong@skku.edu → h***@skku.edu */
    public String masked() {
        String local = value.substring(0, value.indexOf('@'));
        return local.charAt(0) + "***@" + domain();
    }

    /** Redis 키에 메일 원문을 넣지 않으려고 씀 (키 목록이 로그·모니터링에 보일 수 있음). */
    public String hash() {
        return hash(value);
    }

    public static String hash(String value) {
        return Hashes.shortSha256(value);
    }
}
