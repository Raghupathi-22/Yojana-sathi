package com.yojanasathi.ai;

import com.yojanasathi.ai.AiDtos.ExtractRequest;
import com.yojanasathi.ai.AiDtos.ExtractResult;
import com.yojanasathi.ai.AiDtos.ReplyRequest;
import com.yojanasathi.ai.AiDtos.ReplyResult;
import com.yojanasathi.ai.AiDtos.SchemeDraftRequest;
import com.yojanasathi.ai.AiDtos.SchemeDraftResult;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** HTTP client for the Python AI service (ai-service). */
@Component
public class AiClient {

    public static class AiUnavailableException extends RuntimeException {
        public AiUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private final RestClient client;

    public AiClient(AiProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.min(properties.timeoutMs(), 5000));
        factory.setReadTimeout(properties.timeoutMs());
        this.client = builder.baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }

    public ExtractResult extractProfile(ExtractRequest request) {
        return post("/v1/extract-profile", request, ExtractResult.class);
    }

    public ReplyResult reply(ReplyRequest request) {
        return post("/v1/reply", request, ReplyResult.class);
    }

    public SchemeDraftResult schemeDraft(SchemeDraftRequest request) {
        return post("/v1/scheme-draft", request, SchemeDraftResult.class);
    }

    private <T> T post(String path, Object body, Class<T> type) {
        try {
            T result = client.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(type);
            if (result == null) {
                throw new AiUnavailableException("Empty response from AI service", null);
            }
            return result;
        } catch (RestClientException e) {
            throw new AiUnavailableException("AI service is not reachable", e);
        }
    }
}
