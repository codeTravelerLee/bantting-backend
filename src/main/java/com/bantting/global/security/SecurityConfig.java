package com.bantting.global.security;

import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.password.HaveIBeenPwnedRestApiPasswordChecker;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.client.RestClient;

/**
 * 세션 쿠키 기반 (AU-10). CSRF는 SPA용 쿠키 토큰 (AU-12).
 * 로그인은 formLogin 대신 JSON API({@code AuthController}) + {@link SessionLoginHandler}.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            CsrfTokenRepository csrfTokenRepository,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations,
            ObjectProvider<SocialLoginHandlers> socialLoginHandlers)
            throws Exception {
        http.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("BANTTING_SESSION"))
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, "/api/v1/schools/**", "/api/v1/terms", "/api/v1/banners", "/api/v1/partner-stores")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST, "/api/v1/auth/signup/**", "/api/v1/auth/login", "/api/v1/auth/login/mfa",
                                "/api/v1/auth/password-reset/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/oauth2/**")
                        .permitAll()
                        .requestMatchers("/api/admin/**")
                        .hasAnyRole("MODERATOR", "ADMIN")
                        .anyRequest()
                        .authenticated());

        // 웹 슬라이스 테스트처럼 OAuth2 빈이 없는 환경에서는 소셜 로그인을 켜지 않음
        ClientRegistrationRepository registrations = clientRegistrations.getIfAvailable();
        SocialLoginHandlers handlers = socialLoginHandlers.getIfAvailable();
        if (registrations != null && handlers != null) {
            http.oauth2Login(oauth2 -> oauth2.clientRegistrationRepository(registrations)
                    // ingress는 /api만 백엔드로 보내므로 OAuth2 경로도 /api 아래로 옮김
                    .authorizationEndpoint(a -> a.baseUri("/api/v1/auth/oauth2/authorization"))
                    .redirectionEndpoint(r -> r.baseUri("/api/v1/auth/oauth2/callback/*"))
                    // OAuth2 토큰을 세션에 저장하지 않음. 우리 MemberPrincipal로 바꿔 넣는 건 successHandler가 함.
                    .securityContextRepository(new NullSecurityContextRepository())
                    .successHandler(handlers.successHandler())
                    .failureHandler(handlers.failureHandler()));
        }
        return http.build();
    }

    /**
     * {@code spa()}가 만드는 것과 같은 쿠키 저장소를 빈으로 꺼내 둠. 로그인 때 CSRF 토큰을 교체하려면
     * {@link SessionLoginHandler}가 같은 인스턴스를 써야 함.
     */
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
        return repository;
    }

    /**
     * Argon2id ({@code {argon2}} 접두사, AU-03-a). 나중에 파라미터를 올리면
     * 새 id로 인코더를 추가하고 로그인 시 {@code upgradeEncoding}으로 재해시함.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        String id = "argon2";
        return new DelegatingPasswordEncoder(id, Map.of(id, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }

    /**
     * 유출 비밀번호 검사 (AU-06). 기본 RestClient는 타임아웃이 없어서 2초로 묶음.
     * 실패하면 Spring Security 구현이 "유출 아님"으로 처리함 (fail-open).
     * 클러스터 이그레스에서 api.pwnedpasswords.com:443이 열려 있어야 함.
     */
    @Bean
    public CompromisedPasswordChecker compromisedPasswordChecker() {
        var settings = HttpClientSettings.defaults().withTimeouts(Duration.ofSeconds(2), Duration.ofSeconds(2));
        var checker = new HaveIBeenPwnedRestApiPasswordChecker();
        checker.setRestClient(RestClient.builder()
                .baseUrl("https://api.pwnedpasswords.com/range/")
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .build());
        return checker;
    }
}
