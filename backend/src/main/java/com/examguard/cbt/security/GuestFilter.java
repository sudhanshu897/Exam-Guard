package com.examguard.cbt.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;

/**
 * Ensures every request carries a secure HttpOnly guest_id cookie.
 * The cookie is created on first visit and never changes.
 * Controllers read it via GuestFilter.getGuestId(request).
 */
@Component
public class GuestFilter extends OncePerRequestFilter {

    public static final String COOKIE_NAME = "guest_id";
    private static final int MAX_AGE_SECONDS = 60 * 60 * 24 * 365; // 1 year

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String guestId = getGuestId(request);

        if (guestId == null || guestId.isBlank()) {
            guestId = UUID.randomUUID().toString();
            Cookie cookie = new Cookie(COOKIE_NAME, guestId);
            cookie.setHttpOnly(true);
            cookie.setPath("/");
            cookie.setMaxAge(MAX_AGE_SECONDS);
            // SameSite=Lax via raw header because Servlet API < 6 has no setMethod
            response.addHeader("Set-Cookie",
                    COOKIE_NAME + "=" + guestId
                    + "; Path=/; Max-Age=" + MAX_AGE_SECONDS
                    + "; HttpOnly; SameSite=Lax");
        }

        // Stash on request so controllers can read it without re-parsing
        request.setAttribute(COOKIE_NAME, guestId);
        chain.doFilter(request, response);
    }

    /** Reads guest_id cookie from the request (null if absent). */
    public static String getGuestId(HttpServletRequest request) {
        // Try the attribute set by this filter first (fast path)
        Object attr = request.getAttribute(COOKIE_NAME);
        if (attr instanceof String s && !s.isBlank()) return s;

        // Fallback: parse cookies directly
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        return Arrays.stream(cookies)
                .filter(c -> COOKIE_NAME.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }
}
