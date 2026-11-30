package com.triagehub.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentDetailDTO {
    private IncidentDTO incident;
    private List<TriageSuggestionDTO> suggestions;
    private List<SimilarIncidentDTO> similarIncidents;
    private ReviewResultDTO latestFeedback;
}
