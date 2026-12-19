package com.inito.crashParser.modules.reports.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ReportProcessingResultDTO {

    private List<ParsedCrashReportDTO> validReports = new ArrayList<>();
    private int totalReports;
    private int validReportsCount;
    private int duplicateReports;
    private int invalidReports;
}
