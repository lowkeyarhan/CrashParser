package com.inito.crashParser.modules.reports.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class ParsedCrashReportDTO {

    @NotBlank
    private String reportId;

    @NotNull
    private Instant timestamp;

    @NotBlank
    private String release;

    private String userId;

    @NotBlank
    private String device;

    @NotNull
    private Boolean crashed;

    @NotBlank
    private String stackTrace;
}
