package com.betanalyzer.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * The HTTP client used to talk to external data providers.
 *
 * <p>Deliberately explicit about timeouts: a provider that hangs must fail
 * the sync request in seconds rather than pinning a request thread for the
 * default (which is effectively forever on {@code SimpleClientHttpRequestFactory}).
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class ExternalDataConfig {

    /** Supported, key-authenticated host. */
    public static final String OFFICIAL_API = "https://api.sofascore.com/api/v1";

    private final SyncProperties properties;

    /**
     * Resolves the base URL once at startup and writes it back into the
     * properties, so the client, the status endpoint and the UI all report the
     * same host without each re-deriving it.
     */
    @Bean
    public RestClient externalDataRestClient() {
        SyncProperties.SofaScore cfg = properties.getSofascore();
        boolean hasKey = cfg.getApiKey() != null && !cfg.getApiKey().isBlank();

        boolean hasBaseUrl = cfg.getBaseUrl() != null && !cfg.getBaseUrl().isBlank();
        if (!hasBaseUrl && hasKey) {
            cfg.setBaseUrl(OFFICIAL_API);
            log.info("External data: using the official API at {}", cfg.getBaseUrl());
        } else if (!hasBaseUrl) {
            // No key and no explicit URL: stay unconfigured. The app does not call
            // SofaScore's undocumented website endpoints or pose as a browser.
            log.warn("External data: no API key configured, so fixture sync is disabled. "
                    + "Set SOFASCORE_API_KEY (or app.sync.sofascore.base-url for a licensed feed or stub).");
        }

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(cfg.getConnectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(cfg.getReadTimeoutMs()));

        return RestClient.builder()
                .baseUrl(cfg.getBaseUrl() == null ? "" : cfg.getBaseUrl())
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, cfg.getUserAgent())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .requestInterceptor((request, body, execution) -> {
                    if (hasKey) {
                        request.getHeaders().set("X-API-Key", cfg.getApiKey());
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
