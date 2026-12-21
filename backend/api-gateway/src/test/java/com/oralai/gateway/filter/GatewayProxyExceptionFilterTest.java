package com.oralai.gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.ServletException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class GatewayProxyExceptionFilterTest {
    private final GatewayProxyExceptionFilter filter = new GatewayProxyExceptionFilter();

    @Test
    void mapsConnectionFailureToServiceUnavailable() throws Exception {
        MockHttpServletResponse response = invoke(new ConnectException("refused"));
        assertEquals(503, response.getStatus());
        org.junit.jupiter.api.Assertions.assertTrue(response.getContentAsString().contains("SERVICE_UNAVAILABLE"));
    }

    @Test
    void mapsUpstreamTimeoutToGatewayTimeout() throws Exception {
        MockHttpServletResponse response = invoke(new SocketTimeoutException("timed out"));
        assertEquals(504, response.getStatus());
        org.junit.jupiter.api.Assertions.assertTrue(response.getContentAsString().contains("GATEWAY_TIMEOUT"));
    }

    private MockHttpServletResponse invoke(Exception failure) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/subjects");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (servletRequest, servletResponse) -> {
            throw new ServletException(failure);
        });
        return response;
    }
}
