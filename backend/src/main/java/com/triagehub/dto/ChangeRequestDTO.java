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
public class ChangeRequestDTO {
    private String id;
    private String number;
    private String shortDescription;
    private String description;
    private String type;
    private String risk;
    private String state;
    private OffsetDateTime startDate;
    private OffsetDateTime endDate;
    private OffsetDateTime sysUpdatedAt;
    private OffsetDateTime syncedAt;
}
