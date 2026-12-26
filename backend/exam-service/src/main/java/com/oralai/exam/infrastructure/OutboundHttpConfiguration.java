package com.oralai.exam.infrastructure;

import java.net.http.HttpClient;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class OutboundHttpConfiguration {
    @Bean("identityRestClient")
    RestClient identityRestClient(
            @Value("${oralai.services.identity-base-url:http://localhost:8081}") String baseUrl,
            @Value("${oralai.services.connect-timeout:PT2S}") Duration connectTimeout,
            @Value("${oralai.services.read-timeout:PT3S}") Duration readTimeout) {
        return RestClient.builder().baseUrl(validateBaseUrl(baseUrl))
                .requestFactory(requestFactory(connectTimeout, readTimeout)).build();
    }

    @Bean("academicRestClient")
    RestClient academicRestClient(
            @Value("${oralai.services.academic-base-url:http://localhost:8082}") String baseUrl,
            @Value("${oralai.services.connect-timeout:PT2S}") Duration connectTimeout,
            @Value("${oralai.services.read-timeout:PT3S}") Duration readTimeout) {
        return RestClient.builder().baseUrl(validateBaseUrl(baseUrl))
                .requestFactory(requestFactory(connectTimeout, readTimeout)).build();
    }

    private static JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        return factory;
    }

    private static String validateBaseUrl(String baseUrl) {
        URI uri = URI.create(baseUrl);
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
            throw new IllegalArgumentException("Invalid service base URL: " + baseUrl);
        }
        return uri.toString();
    }
}
