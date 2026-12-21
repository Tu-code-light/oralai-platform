package com.oralai.gateway.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class GatewayProxyExceptionFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException exception) {
            int status = mapStatus(exception);
            if (status == 0 || response.isCommitted()) {
                throw exception;
            }
            response.resetBuffer();
            response.setStatus(status);
            response.setContentType("application/json");
            String code = status == HttpServletResponse.SC_GATEWAY_TIMEOUT
                    ? "GATEWAY_TIMEOUT"
                    : "SERVICE_UNAVAILABLE";
            String message = status == HttpServletResponse.SC_GATEWAY_TIMEOUT
                    ? "Upstream service timed out"
                    : "Upstream service is unavailable";
            response.getWriter().write(
                    "{\"success\":false,\"message\":\"" + message + "\",\"code\":\"" + code
                            + "\",\"errors\":[],\"timestamp\":\"" + Instant.now() + "\"}");
        }
    }

    private static int mapStatus(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return HttpServletResponse.SC_GATEWAY_TIMEOUT;
            }
            if (cause instanceof ConnectException
                    || cause instanceof UnknownHostException
                    || cause instanceof NoRouteToHostException) {
                return HttpServletResponse.SC_SERVICE_UNAVAILABLE;
            }
        }
        return 0;
    }
}
