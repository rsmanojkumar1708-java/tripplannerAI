package com.wallet.demo.security;

import com.wallet.demo.exception.WalletException;
import com.wallet.demo.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class ApiAuthenticationInterceptor implements HandlerInterceptor {

    public static final String USER_ID_ATTRIBUTE = "authenticatedUserId";
    private static final String AUTH_COOKIE = "kerala_auth";

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public ApiAuthenticationInterceptor(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = authCookie(request);
        Long userId;
        if (token != null) {
            userId = tokenService.extractUserIdFromToken(token);
        } else {
            String authorization = request.getHeader("Authorization");
            if (authorization == null || authorization.isBlank()) {
                throw new WalletException(HttpStatus.UNAUTHORIZED, "Authentication required. Please log in.");
            }
            userId = tokenService.extractUserId(authorization);
        }

        if (!userRepository.existsById(userId)) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Session is no longer valid");
        }
        request.setAttribute(USER_ID_ATTRIBUTE, userId);
        return true;
    }

    private static String authCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (AUTH_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
