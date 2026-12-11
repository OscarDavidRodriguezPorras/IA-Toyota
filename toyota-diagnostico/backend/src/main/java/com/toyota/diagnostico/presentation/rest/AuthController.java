package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.AuthService;
import com.toyota.diagnostico.application.service.LoginResult;
import com.toyota.diagnostico.infrastructure.security.AppAuthentication;
import com.toyota.diagnostico.presentation.dto.LoginRequest;
import com.toyota.diagnostico.presentation.dto.LoginResponse;
import com.toyota.diagnostico.presentation.dto.MeResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.login(request.username(), request.password());
        long seconds = Math.max(0, Duration.between(Instant.now(), result.expiresAt()).getSeconds());
        return new LoginResponse(result.accessToken(), "Bearer", seconds, MeResponse.from(result.user()));
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthUser user) {
        return MeResponse.from(user);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(Authentication authentication) {
        AppAuthentication auth = (AppAuthentication) authentication;
        authService.logout(auth.user(), auth.tokenId(), auth.tokenExpiresAt());
    }
}
