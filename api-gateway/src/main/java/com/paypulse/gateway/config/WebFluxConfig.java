package com.paypulse.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * Serves the interactive FinTech dashboard console directly at / and /index.html.
 */
@Configuration
public class WebFluxConfig {

    @Bean
    public RouterFunction<ServerResponse> indexRouter() {
        return RouterFunctions.route(
                RequestPredicates.GET("/").or(RequestPredicates.GET("/index.html")),
                request -> ServerResponse.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .bodyValue(new ClassPathResource("static/index.html"))
        );
    }
}
