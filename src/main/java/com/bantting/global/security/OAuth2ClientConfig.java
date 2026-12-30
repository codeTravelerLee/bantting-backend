package com.bantting.global.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

/**
 * 구글·카카오 OIDC (AU-04). Boot 프로퍼티 대신 코드로 등록하는 이유:
 *
 * <ul>
 *   <li>{@code issuer-uri}를 프로퍼티로 주면 Boot가 기동할 때 discovery 문서를 받으러 나감 → 외부가 안 되면 앱이 안 뜸.
 *       엔드포인트를 직접 적고 issuer만 넣어 ID 토큰의 iss 검증은 유지함.
 *   <li>Spring Security 7의 OidcUserService는 userinfo URI가 있으면 무조건 호출함. 우리는 ID 토큰의 sub만 쓰므로
 *       userinfo를 비워 불필요한 외부 호출을 없앰.
 *   <li>scope는 openid만. 이름·이메일·프로필 사진을 받지 않음 — 계정은 학교 메일이고, 안 받은 개인정보는 유출될 일도 없음.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class OAuth2ClientConfig {

    static final String REDIRECT_URI = "{baseUrl}/api/v1/auth/oauth2/callback/{registrationId}";

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(
            @Value("${bantting.oauth2.google.client-id:local-google-client-id}") String googleId,
            @Value("${bantting.oauth2.google.client-secret:local-google-secret}") String googleSecret,
            @Value("${bantting.oauth2.kakao.client-id:local-kakao-client-id}") String kakaoId,
            @Value("${bantting.oauth2.kakao.client-secret:local-kakao-secret}") String kakaoSecret) {
        ClientRegistration google = ClientRegistration.withRegistrationId(SocialProvider.GOOGLE.registrationId())
                .clientId(googleId)
                .clientSecret(googleSecret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(REDIRECT_URI)
                .scope("openid")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .issuerUri("https://accounts.google.com")
                .userNameAttributeName(IdTokenClaimNames.SUB)
                .clientName("Google")
                .build();

        // 카카오 개발자 콘솔: 카카오 로그인 ON, OpenID Connect ON, Redirect URI 등록, Client Secret 사용
        ClientRegistration kakao = ClientRegistration.withRegistrationId(SocialProvider.KAKAO.registrationId())
                .clientId(kakaoId)
                .clientSecret(kakaoSecret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(REDIRECT_URI)
                .scope("openid")
                .authorizationUri("https://kauth.kakao.com/oauth/authorize")
                .tokenUri("https://kauth.kakao.com/oauth/token")
                .jwkSetUri("https://kauth.kakao.com/.well-known/jwks.json")
                .issuerUri("https://kauth.kakao.com")
                .userNameAttributeName(IdTokenClaimNames.SUB)
                .clientName("Kakao")
                .build();

        return new InMemoryClientRegistrationRepository(google, kakao);
    }
}
