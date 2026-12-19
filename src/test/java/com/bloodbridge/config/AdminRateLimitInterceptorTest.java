package com.bloodbridge.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class AdminRateLimitInterceptorTest {

    @Test
    void rejectsAdminRequestsAfterThePerMinuteLimit() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        AdminRateLimitInterceptor interceptor = new AdminRateLimitInterceptor(objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/dashboard");
        request.setRemoteAddr("127.0.0.1");

        for (int attempt = 0; attempt < 120; attempt++) {
            assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                    .isTrue();
        }

        MockHttpServletResponse limitedResponse = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(request, limitedResponse, new Object())).isFalse();
        assertThat(limitedResponse.getStatus()).isEqualTo(429);
        assertThat(limitedResponse.getHeader("Retry-After")).isNotNull();
        JsonNode error = objectMapper.readTree(limitedResponse.getContentAsString());
        assertThat(error.path("status").asInt()).isEqualTo(429);
        assertThat(error.path("message").asText()).contains("rate limit");
    }
}
