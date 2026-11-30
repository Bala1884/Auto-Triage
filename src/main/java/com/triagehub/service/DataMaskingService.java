package com.triagehub.service;

import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class DataMaskingService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "\\b(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\b"
    );

    private static final Pattern IPV6_PATTERN = Pattern.compile(
            "\\b(?:[0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}\\b"
    );

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "\\b(?:\\+?\\d{1,3}[-.\\s]?)?\\(?\\d{3}\\)?[-.\\s]?\\d{3}[-.\\s]?\\d{4}\\b"
    );

    private static final Pattern USER_ID_PATTERN = Pattern.compile(
            "\\b(?:USR|EMP|CORP|EXT)[0-9]{4,8}\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SSN_PATTERN = Pattern.compile(
            "\\b\\d{3}-\\d{2}-\\d{4}\\b"
    );

    /**
     * Sanitizes input text by redacting PII before dispatching to the LLM agent.
     *
     * @param rawText the raw incident text (short description, description)
     * @return PII-masked string
     */
    public String mask(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return "";
        }

        String masked = rawText;
        masked = EMAIL_PATTERN.matcher(masked).replaceAll("[EMAIL_MASKED]");
        masked = IPV4_PATTERN.matcher(masked).replaceAll("[IP_MASKED]");
        masked = IPV6_PATTERN.matcher(masked).replaceAll("[IP_MASKED]");
        masked = PHONE_PATTERN.matcher(masked).replaceAll("[PHONE_MASKED]");
        masked = USER_ID_PATTERN.matcher(masked).replaceAll("[USER_ID_MASKED]");
        masked = SSN_PATTERN.matcher(masked).replaceAll("[ID_MASKED]");

        return masked;
    }
}
