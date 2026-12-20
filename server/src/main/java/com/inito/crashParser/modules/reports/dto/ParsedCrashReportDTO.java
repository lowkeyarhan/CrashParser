package com.inito.crashParser.modules.reports.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class ParsedCrashReportDTO {

    @NotBlank
    @Size(max = 100)
    private String reportId;

    @NotNull
    private Instant timestamp;

    @NotBlank
    @Size(max = 50)
    private String release;

    @Size(max = 100)
    private String userId;

    @NotBlank
    @Size(max = 255)
    private String device;

    @NotNull
    private Boolean crashed;

    @NotBlank
    @Size(max = 100000)
    private String stackTrace;
}
