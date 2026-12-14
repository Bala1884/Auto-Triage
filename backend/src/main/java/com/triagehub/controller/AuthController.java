package com.triagehub.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.LoginRequest;
import com.triagehub.dto.UserDTO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Endpoints for reviewer login and session status")
public class AuthController {

    private final AuthenticationManager authenticationManager;

    private static final Map<String, Map<String, String>> USER_PROFILES = Map.of(
            "reviewer", Map.of("name", "Sarah Chen", "email", "sarah.chen@company.com"),
            "admin", Map.of("name", "Alex Rivera", "email", "alex.rivera@company.com")
    );

    @Operation(summary = "Authenticate reviewer with username and password")
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );

            SecurityContext securityContext = SecurityContextHolder.getContext();
            securityContext.setAuthentication(authentication);

            HttpSession session = httpRequest.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, securityContext);

            UserDTO user = buildUserDTO(authentication);
            log.info("Reviewer '{}' ({}) authenticated successfully", user.getUsername(), user.getEmail());
            return ResponseEntity.ok(user);

        } catch (BadCredentialsException ex) {
            log.warn("Failed login attempt for username: '{}'", request.getUsername());
            return ResponseEntity.status(401).body(Map.of("message", "Invalid username or password"));
        }
    }

    @Operation(summary = "Get current authenticated user profile")
    @GetMapping("/me")
    public ResponseEntity<UserDTO> getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.ok(UserDTO.builder().authenticated(false).build());
        }
        return ResponseEntity.ok(buildUserDTO(authentication));
    }

    @Operation(summary = "Logout current user session")
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest httpRequest) {
        SecurityContextHolder.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    private UserDTO buildUserDTO(Authentication authentication) {
        String username = authentication.getName();
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        Map<String, String> profile = USER_PROFILES.getOrDefault(username.toLowerCase(),
                Map.of("name", username, "email", username + "@company.com"));

        return UserDTO.builder()
                .username(username)
                .name(profile.get("name"))
                .email(profile.get("email"))
                .roles(roles)
                .authenticated(true)
                .build();
    }
}
