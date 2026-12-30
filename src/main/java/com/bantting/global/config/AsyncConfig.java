package com.bantting.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * {@code @Async}는 가상 스레드 실행기로 돎 (spring.threads.virtual.enabled=true, BE-29).
 * 메일 발송처럼 느린 외부 호출을 요청 스레드에서 떼어낼 때 씀.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfig {}
