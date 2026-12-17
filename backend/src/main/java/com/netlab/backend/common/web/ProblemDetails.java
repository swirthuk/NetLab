package com.netlab.backend.common.web;

import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Единая фабрика Problem Details для REST API и обработчиков безопасности.
 */
public final class ProblemDetails {

    private ProblemDetails() {
    }

    public static ProblemDetail create(HttpStatus status, String code, String detail, String traceId) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        problem.setType(typeFor(code));
        problem.setProperty("code", code);
        problem.setProperty("traceId", traceId);
        return problem;
    }

    public static URI typeFor(String code) {
        return URI.create("urn:netlab:error:" + code.toLowerCase(Locale.ROOT).replace('_', '-'));
    }
}
