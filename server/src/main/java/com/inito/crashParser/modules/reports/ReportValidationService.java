package com.inito.crashParser.modules.reports;

import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ReportValidationService {

    @Autowired
    private Validator validator;

    // Checks all validation annotations on the report; true if there are no violations.
    public boolean isValid(ParsedCrashReportDTO report) {
        return validator.validate(report).isEmpty();
    }
}
