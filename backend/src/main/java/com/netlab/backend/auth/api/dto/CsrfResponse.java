package com.netlab.backend.auth.api.dto;

public record CsrfResponse(String headerName, String token) {
}
