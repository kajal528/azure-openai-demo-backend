package com.azure_openai_poc.demo.config;

import com.azure_openai_poc.demo.repository.SessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * Runs before every /api request. Reads the browser's session id from the
 * X-Session-Id header, marks the session as active, and makes the id available
 * to controllers as the request attribute "sessionId".
 */
@Component
public class SessionInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Session-Id";
    public static final String ATTRIBUTE = "sessionId";

    private final SessionRepository sessions;

    public SessionInterceptor(SessionRepository sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        // Browser pre-flight (CORS) requests carry no custom headers
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        UUID sessionId;

        try {
            sessionId = UUID.fromString(request.getHeader(HEADER));
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Missing or invalid session id");
        }

        sessions.touch(sessionId);
        request.setAttribute(ATTRIBUTE, sessionId);

        return true;
    }
}