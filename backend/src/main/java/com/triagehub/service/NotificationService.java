package com.triagehub.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.triagehub.model.Incident;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final JavaMailSender mailSender;

    @Value("${notification.alert-recipient:oncall-support@company.com}")
    private String alertRecipient;

    @Value("${notification.from-address:autotriage-hub@company.com}")
    private String fromAddress;

    /**
     * Dispatches an asynchronous email alert if the incident is P1 (Critical) or P2 (High).
     *
     * @param incident newly ingested incident
     */
    @Async
    public void sendP1P2AlertIfNeeded(Incident incident) {
        if (incident == null || incident.getPriority() == null) {
            return;
        }

        String priority = incident.getPriority().toUpperCase();
        if ("P1".equals(priority) || "P2".equals(priority)) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(fromAddress);
                message.setTo(alertRecipient);
                message.setSubject(String.format("[SEVERITY ALERT %s] %s: %s",
                        priority, incident.getNumber(), incident.getShortDescription()));
                message.setText(String.format("""
                        Incident Auto-Triage Hub Alert
                        --------------------------------------------
                        Ticket Number: %s
                        Priority: %s
                        Category: %s
                        Assigned Team: %s
                        State: %s
                        Created At: %s
                        
                        Summary:
                        %s
                        
                        Full Details:
                        %s
                        --------------------------------------------
                        Please review immediately on the Auto-Triage Hub Dashboard.
                        """,
                        incident.getNumber(),
                        incident.getPriority(),
                        incident.getCategory(),
                        incident.getAssignmentGroup(),
                        incident.getState(),
                        incident.getSysCreatedAt(),
                        incident.getShortDescription(),
                        incident.getDescription() != null ? incident.getDescription() : "N/A"
                ));

                mailSender.send(message);
                log.info("Dispatched {} email notification for incident {} to {}", priority, incident.getNumber(), alertRecipient);
            } catch (Exception e) {
                log.error("Failed to dispatch email alert for incident {}: {}", incident.getNumber(), e.getMessage());
            }
        }
    }
}
