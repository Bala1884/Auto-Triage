package com.triagehub.service.triage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.Incident;

@Service
public class RuleBasedTriageEngine {

    public TriageSuggestionDTO evaluate(Incident incident) {
        String combinedText = ((incident.getShortDescription() != null ? incident.getShortDescription() : "") + " " +
                               (incident.getDescription() != null ? incident.getDescription() : "")).toLowerCase(Locale.ROOT);

        // 1. Suggest Category
        String category = predictCategory(combinedText);

        // 2. Suggest Priority
        String priority = predictPriority(combinedText);

        // 3. Suggest Assignment Group
        String assignmentGroup = predictAssignmentGroup(category, combinedText);

        // 4. Calculate Confidence Score based on keyword match hits
        double confidence = calculateConfidence(combinedText, category);

        // 5. Build Reasoning
        String reasoning = buildReasoning(category, priority, assignmentGroup, combinedText);

        return TriageSuggestionDTO.builder()
                .incidentId(incident.getId())
                .suggestedCategory(category)
                .suggestedPriority(priority)
                .suggestedAssignmentGroup(assignmentGroup)
                .confidenceScore(BigDecimal.valueOf(confidence).setScale(2, RoundingMode.HALF_UP))
                .source("RULE")
                .reasoning(reasoning)
                .build();
    }

    private String predictCategory(String text) {
        int dbScore = countMatches(text, "database", "postgres", "mysql", "sql", "db", "pool", "query", "deadlock", "hikari", "replica");
        int netScore = countMatches(text, "network", "router", "switch", "bgp", "vpn", "firewall", "latency", "packet", "dns", "gateway", "wan", "peering");
        int softScore = countMatches(text, "software", "exception", "nullpointer", "500", "bug", "deploy", "api", "microservice", "auth", "login", "code", "leak");
        int hwScore = countMatches(text, "hardware", "disk", "server", "rack", "power", "pdu", "laptop", "monitor", "docking", "chassis", "fan");

        int max = Math.max(Math.max(dbScore, netScore), Math.max(softScore, hwScore));
        if (max == 0) {
            return "Software"; // Default baseline
        }
        if (max == dbScore) return "Database";
        if (max == netScore) return "Network";
        if (max == hwScore) return "Hardware";
        return "Software";
    }

    private String predictPriority(String text) {
        if (containsAny(text, "critical", "outage", "production", "prod", "exhausted", "down", "unreachable", "emergency")) {
            return "P1";
        }
        if (containsAny(text, "high", "latency", "spike", "degraded", "flapping", "timeout", "packet drop")) {
            return "P2";
        }
        if (containsAny(text, "minor", "laptop", "monitor", "display", "peripheral", "docking", "dock", "request")) {
            return "P4";
        }
        return "P3";
    }

    private String predictAssignmentGroup(String category, String text) {
        return switch (category) {
            case "Database" -> "DBA Support";
            case "Network" -> "Network Operations";
            case "Hardware" -> "Hardware Infrastructure";
            case "Software" -> {
                if (containsAny(text, "frontend", "ui", "spa", "css", "chunk", "browser", "react", "angular")) {
                    yield "Frontend Engineering";
                }
                yield "Core Backend";
            }
            default -> "Core Backend";
        };
    }

    private double calculateConfidence(String text, String category) {
        int hits = countCategoryHits(text, category);
        if (hits >= 3) return 0.88;
        if (hits == 2) return 0.82;
        if (hits == 1) return 0.74;
        return 0.65;
    }

    private String buildReasoning(String category, String priority, String group, String text) {
        List<String> matchedTerms = new ArrayList<>();
        if (category.equals("Database") && containsAny(text, "database", "postgres", "pool", "query", "db")) {
            matchedTerms.add("database terminology");
        } else if (category.equals("Network") && containsAny(text, "network", "router", "latency", "packet", "gateway")) {
            matchedTerms.add("networking infrastructure terms");
        } else if (category.equals("Hardware") && containsAny(text, "hardware", "laptop", "monitor", "power", "rack")) {
            matchedTerms.add("hardware peripheral keywords");
        } else {
            matchedTerms.add("application service patterns");
        }

        if (priority.equals("P1")) {
            matchedTerms.add("critical business impact markers");
        } else if (priority.equals("P2")) {
            matchedTerms.add("high severity degradation keywords");
        }

        return String.format("Stage A Rule Engine: Matched %s. Routed to %s with %s priority.",
                String.join(" and ", matchedTerms), group, priority);
    }

    private int countMatches(String text, String... keywords) {
        int count = 0;
        for (String kw : keywords) {
            if (text.contains(kw)) {
                count++;
            }
        }
        return count;
    }

    private int countCategoryHits(String text, String category) {
        return switch (category) {
            case "Database" -> countMatches(text, "database", "postgres", "mysql", "sql", "pool", "query");
            case "Network" -> countMatches(text, "network", "router", "switch", "latency", "packet", "gateway");
            case "Hardware" -> countMatches(text, "hardware", "server", "power", "laptop", "monitor");
            default -> countMatches(text, "software", "exception", "bug", "deploy", "api", "auth");
        };
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }
}
