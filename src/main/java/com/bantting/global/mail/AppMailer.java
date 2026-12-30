package com.bantting.global.mail;

import java.util.Map;

/**
 * 메일 발송 포트. 업체(SES, 조직 SMTP 등)가 아직 정해지지 않아 인터페이스 뒤에 둠 (NT-05).
 * 로컬은 Mailpit SMTP로 받음.
 */
public interface AppMailer {

    /**
     * @param template {@code templates/mail/{template}.html}
     */
    void send(String to, String subject, String template, Map<String, Object> variables);
}
