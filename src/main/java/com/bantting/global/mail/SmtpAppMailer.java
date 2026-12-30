package com.bantting.global.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Component
public class SmtpAppMailer implements AppMailer {

    private static final Logger log = LoggerFactory.getLogger(SmtpAppMailer.class);

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String from;

    public SmtpAppMailer(
            JavaMailSender mailSender,
            TemplateEngine templateEngine,
            @Value("${bantting.mail.from:반띵 <no-reply@bantting.example>}") String from) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
    }

    /** 요청 스레드를 붙잡지 않도록 비동기로 보냄. 실패해도 사용자는 "다시 받기"로 재시도할 수 있음. */
    @Async
    @Override
    public void send(String to, String subject, String template, Map<String, Object> variables) {
        try {
            String html = templateEngine.process("mail/" + template, new Context(Locale.KOREAN, variables));
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException | MailException e) {
            // 받는 주소는 개인정보라 로그에 남기지 않음
            log.warn("Mail send failed: template={}", template, e);
        }
    }
}
