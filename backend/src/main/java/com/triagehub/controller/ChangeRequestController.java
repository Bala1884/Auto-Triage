package com.triagehub.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.ChangeRequestDTO;
import com.triagehub.model.ChangeRequest;
import com.triagehub.repository.ChangeRequestRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/changes")
@RequiredArgsConstructor
@Tag(name = "Change Requests", description = "Endpoints for viewing synced Change Requests (read-only)")
public class ChangeRequestController {

    private final ChangeRequestRepository changeRequestRepository;

    @Operation(summary = "Fetch paginated change requests with filters")
    @GetMapping
    public ResponseEntity<Page<ChangeRequestDTO>> getChangeRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String search) {

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "sysUpdatedAt"));
        Page<ChangeRequest> changes = changeRequestRepository.findWithFilters(type, state, search, pageRequest);

        Page<ChangeRequestDTO> dtos = changes.map(c -> ChangeRequestDTO.builder()
                .id(c.getId())
                .number(c.getNumber())
                .shortDescription(c.getShortDescription())
                .description(c.getDescription())
                .type(c.getType())
                .risk(c.getRisk())
                .state(c.getState())
                .startDate(c.getStartDate())
                .endDate(c.getEndDate())
                .sysUpdatedAt(c.getSysUpdatedAt())
                .syncedAt(c.getSyncedAt())
                .build());

        return ResponseEntity.ok(dtos);
    }
}
