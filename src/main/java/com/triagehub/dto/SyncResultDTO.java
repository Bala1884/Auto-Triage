package com.triagehub.dto;

import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncResultDTO {
    private String jobType;
    private String status;
    private int recordsSynced;
    private long durationMs;
    private String errorDetails;
    private OffsetDateTime watermark;
}
