package com.bantting.chat.service;

import com.bantting.member.service.MemberQueryService;
import com.bantting.post.event.PostActivityEvent;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** 글에서 일어난 일을 채팅방에 한 줄로 남김 ("○○님이 참여했어요"). */
@Component
@RequiredArgsConstructor
public class ChatSystemMessages {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("M월 d일 HH:mm").withZone(ZoneId.of("Asia/Seoul"));

    private final ChatService chatService;
    private final MemberQueryService memberQueryService;

    /** 커밋된 뒤에, 새 트랜잭션으로. 원래 작업이 롤백되면 메시지도 안 남음. */
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(PostActivityEvent e) {
        String actor = e.actorId() == null ? "" : memberQueryService.getSummaries(List.of(e.actorId())).get(e.actorId()).nickname();
        String text = switch (e.type()) {
            case JOINED -> actor + "님이 참여했어요.";
            case LEFT -> actor + "님이 나갔어요.";
            case CLOSED -> e.dueAt() == null
                    ? "모집이 마감됐어요."
                    : "모집이 마감됐어요. " + TIME.format(e.dueAt()) + "까지 방장에게 송금해 주세요.";
            case PAYMENT_SENT -> actor + "님이 송금했다고 표시했어요.";
            case PAYMENT_CONFIRMED -> "방장이 입금을 확인했어요.";
            case PAYMENT_NOT_RECEIVED -> "방장이 통장에서 입금을 찾지 못해 '송금 전'으로 되돌렸어요.";
            case PARTICIPANT_REMOVED -> "방장이 참여자를 내보냈어요.";
            case EDITED_NEEDS_RECONFIRM -> "방장이 조건을 바꿨어요. 참여자는 다시 확인해 주세요.";
            case RECONFIRM_EXPIRED -> "변경된 조건에 응답하지 않은 참여자가 빠졌어요.";
            case CANCELLED -> "반띵이 취소됐어요.";
            case COMPLETED -> "반띵 완료! 서로 후기를 남겨 주세요.";
            case PAYMENT_OVERDUE -> "입금 기한이 지났어요. 아직 송금하지 않았다면 서둘러 주세요.";
        };
        chatService.system(e.postId(), e.postPublicId(), text);
    }
}
