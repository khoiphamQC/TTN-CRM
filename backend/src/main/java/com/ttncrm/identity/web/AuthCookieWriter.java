package com.ttncrm.identity.web;

import com.ttncrm.shared.security.CookieProperties;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.security.JwtProperties;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookieWriter {

    private final JwtProperties jwtProperties;
    private final CookieProperties cookieProperties;

    public AuthCookieWriter(JwtProperties jwtProperties, CookieProperties cookieProperties) {
        this.jwtProperties = jwtProperties;
        this.cookieProperties = cookieProperties;
    }

    public void writeAuthCookies(HttpServletResponse response, String accessToken, String refreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.ACCESS_COOKIE_NAME,
                accessToken,
                jwtProperties.accessTtlSeconds()
        ).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.REFRESH_COOKIE_NAME,
                refreshToken,
                jwtProperties.refreshTtlSeconds()
        ).toString());
    }

    public void clearAuthCookies(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "", 0).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(JwtAuthenticationFilter.REFRESH_COOKIE_NAME, "", 0).toString());
    }

    private ResponseCookie buildCookie(String name, String value, long maxAgeSeconds) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path("/")
                .maxAge(maxAgeSeconds)
                .build();
    }
}
