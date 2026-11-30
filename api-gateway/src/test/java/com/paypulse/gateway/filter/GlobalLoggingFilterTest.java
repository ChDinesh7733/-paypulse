package com.paypulse.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalLoggingFilterTest {

    private GlobalLoggingFilter filter;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new GlobalLoggingFilter();
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
    }

    @Test
    void testFilter_GeneratesTraceId_WhenMissing() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets/test").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        String traceIdHeader = exchange.getResponse().getHeaders().getFirst(GlobalLoggingFilter.TRACE_ID_HEADER);
        assertThat(traceIdHeader).isNotNull();
        assertThat(traceIdHeader).isNotBlank();
    }

    @Test
    void testFilter_PreservesTraceId_WhenProvided() {
        String existingTrace = "client-trace-12345";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/payments/test")
                .header(GlobalLoggingFilter.TRACE_ID_HEADER, existingTrace)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        String traceIdHeader = exchange.getResponse().getHeaders().getFirst(GlobalLoggingFilter.TRACE_ID_HEADER);
        assertThat(traceIdHeader).isEqualTo(existingTrace);
    }

    @Test
    void testOrder_IsHighestPrecedence() {
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }
}
