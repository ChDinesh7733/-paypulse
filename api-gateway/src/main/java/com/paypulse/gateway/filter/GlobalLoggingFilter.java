package com.paypulse.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Global reactive filter injecting distributed trace IDs (X-Trace-Id)
 * and logging inbound and outbound request latencies.
 */
@Component
@Slf4j
public class GlobalLoggingFilter implements GlobalFilter, Ordered {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startTime = System.currentTimeMillis();

        ServerHttpRequest request = exchange.getRequest();
        String traceId = request.getHeaders().getFirst(TRACE_ID_HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }

        final String activeTraceId = traceId;

        // Propagate trace ID to downstream microservices and clients
        ServerHttpRequest mutatedRequest = request.mutate()
                .header(TRACE_ID_HEADER, activeTraceId)
                .build();

        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(mutatedRequest)
                .build();

        mutatedExchange.getResponse().getHeaders().add(TRACE_ID_HEADER, activeTraceId);

        log.info("GATEWAY INBOUND: [{}] {} | traceId=[{}]",
                request.getMethod(), request.getURI().getPath(), activeTraceId);

        return chain.filter(mutatedExchange).then(Mono.fromRunnable(() -> {
            long durationMs = System.currentTimeMillis() - startTime;
            var statusCode = mutatedExchange.getResponse().getStatusCode();
            log.info("GATEWAY OUTBOUND: [{}] {} | status=[{}] | duration={}ms | traceId=[{}]",
                    request.getMethod(), request.getURI().getPath(), statusCode, durationMs, activeTraceId);
        }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
