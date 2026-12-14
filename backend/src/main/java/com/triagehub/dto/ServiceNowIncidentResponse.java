package com.triagehub.dto;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ServiceNowIncidentResponse {

    @JsonProperty("result")
    private List<ServiceNowIncidentRecord> result;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ServiceNowIncidentRecord {
        @JsonProperty("sys_id")
        private String sysId;

        @JsonProperty("number")
        private String number;

        @JsonProperty("short_description")
        private String shortDescription;

        @JsonProperty("description")
        private String description;

        @JsonProperty("priority")
        private String priority;

        @JsonProperty("category")
        private String category;

        @JsonProperty("assignment_group")
        private Object assignmentGroup; // can be a string or object in ServiceNow

        @JsonProperty("incident_state")
        private String incidentState;

        @JsonProperty("state")
        private String state;

        @JsonProperty("sys_created_on")
        private String sysCreatedOn;

        @JsonProperty("sys_updated_on")
        private String sysUpdatedOn;
    }
}
