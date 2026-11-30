package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DataMaskingServiceTest {

    private DataMaskingService maskingService;

    @BeforeEach
    void setUp() {
        maskingService = new DataMaskingService();
    }

    @Test
    void shouldMaskEmailAddress() {
        String input = "User john.doe@company.com reported database timeout.";
        String output = maskingService.mask(input);

        assertFalse(output.contains("john.doe@company.com"));
        assertTrue(output.contains("[EMAIL_MASKED]"));
    }

    @Test
    void shouldMaskIpv4AndIpv6Addresses() {
        String input = "Server 192.168.1.100 and gateway 10.0.0.1 failed to route.";
        String output = maskingService.mask(input);

        assertFalse(output.contains("192.168.1.100"));
        assertFalse(output.contains("10.0.0.1"));
        assertTrue(output.contains("[IP_MASKED]"));
    }

    @Test
    void shouldMaskEmployeeAndUserIds() {
        String input = "Reported by employee EMP88219 and CORP10492.";
        String output = maskingService.mask(input);

        assertFalse(output.contains("EMP88219"));
        assertFalse(output.contains("CORP10492"));
        assertTrue(output.contains("[USER_ID_MASKED]"));
    }

    @Test
    void shouldMaskPhoneNumbers() {
        String input = "Call back user at +1 (555) 234-5678 immediately.";
        String output = maskingService.mask(input);

        assertFalse(output.contains("555-234-5678"));
        assertTrue(output.contains("[PHONE_MASKED]"));
    }

    @Test
    void shouldHandleEmptyOrNullInputGracefully() {
        assertEquals("", maskingService.mask(null));
        assertEquals("", maskingService.mask(""));
    }
}
