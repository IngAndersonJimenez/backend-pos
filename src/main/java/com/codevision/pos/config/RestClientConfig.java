package com.codevision.pos.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Slf4j
@Configuration
public class RestClientConfig {

    @Value("${rest.template.connection.timeout:5000}")
    private int connectionTimeout;

    @Value("${rest.template.read.timeout:10000}")
    private int readTimeout;

    @Bean
    public RestClient restClient(ClientHttpRequestFactory clientHttpRequestFactory) {
        log.info("Configurando RestClient con timeouts - Connection: {}ms, Read: {}ms",
                connectionTimeout, readTimeout);

        return RestClient.builder()
                .requestFactory(clientHttpRequestFactory)
                .requestInterceptor((request, body, execution) -> {
                    log.debug("Ejecutando petición HTTP: {} {}", request.getMethod(), request.getURI());
                    return execution.execute(request, body);
                })
                .build();
    }

    @Bean
    public ClientHttpRequestFactory clientHttpRequestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectionTimeout));
        factory.setReadTimeout(Duration.ofMillis(readTimeout));
        return factory;
    }
}
