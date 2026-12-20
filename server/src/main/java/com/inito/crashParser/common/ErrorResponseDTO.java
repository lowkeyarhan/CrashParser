package com.inito.crashParser.common;

import lombok.Getter;

import java.time.Instant;

@Getter
public class ErrorResponseDTO {

    private final Instant timestamp;
    private final int status;
    private final String message;

    // Builds the standard error body returned by every failed API call.
    public ErrorResponseDTO(int status, String message) {
        this.timestamp = Instant.now();
        this.status = status;
        this.message = message;
    }
}
