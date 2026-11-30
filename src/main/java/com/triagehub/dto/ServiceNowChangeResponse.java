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
public class ServiceNowChangeResponse {

    @JsonProperty("result")
    private List<ServiceNowChangeRecord> result;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ServiceNowChangeRecord {
        @JsonProperty("sys_id")
        private String sysId;

        @JsonProperty("number")
        private String number;

        @JsonProperty("short_description")
        private String shortDescription;

        @JsonProperty("description")
        private String description;

        @JsonProperty("type")
        private String type;

        @JsonProperty("risk")
        private String risk;

        @JsonProperty("state")
        private String state;

        @JsonProperty("start_date")
        private String startDate;

        @JsonProperty("end_date")
        private String endDate;

        @JsonProperty("sys_updated_on")
        private String sysUpdatedOn;
    }
}
