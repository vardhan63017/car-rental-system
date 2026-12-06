package com.rentaly.shared.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Forwards client-side React routes (e.g. /cars, /dashboard, /login) to
 * index.html so React Router can handle them, while letting API calls,
 * CSRF, error handling and real static resources pass through unchanged.
 */
@Component
public class SpaFallbackFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        // These are handled by Spring MVC / static resource handling directly.
        return path.startsWith("/api/")
                || path.equals("/csrf-token")
                || path.startsWith("/error")
                || path.startsWith("/static/")
                || path.contains(".");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        // Client-side route: serve the SPA entry point.
        request.getRequestDispatcher("/index.html").forward(request, response);
    }
}
