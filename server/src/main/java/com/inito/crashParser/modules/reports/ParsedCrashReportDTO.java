package com.inito.crashParser.modules.reports;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class ParsedCrashReportDTO {

    private String reportId;
    private Instant timestamp;
    private String release;
    private String userId;
    private String device;
    private Boolean crashed;
    private String stackTrace;
}
