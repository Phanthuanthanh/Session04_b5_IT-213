package com.example.ss04_hw05_phanthuanthanh_176.controller;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import com.example.ss04_hw05_phanthuanthanh_176.repository.IncidentRepository;
import com.example.ss04_hw05_phanthuanthanh_176.service.IncidentETLService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/incidents")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentETLService incidentETLService;
    private final IncidentRepository incidentRepository;

    @PostMapping("/process")
    public ResponseEntity<IncidentReport> processIncident(
            @RequestBody RawMessageDto request,
            @RequestParam(defaultValue = "false") boolean simulateAlertFailure) {
        IncidentReport report = incidentETLService.processIncident(request.getRawMessage(), simulateAlertFailure);
        return ResponseEntity.ok(report);
    }

    @GetMapping
    public ResponseEntity<List<IncidentReport>> getAllIncidents() {
        return ResponseEntity.ok(incidentRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidentReport> getIncidentById(@PathVariable Long id) {
        return incidentRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Data
    public static class RawMessageDto {
        private String rawMessage;
    }
}
