package com.nexorape.safework.service.iam.interfaces.rest;

import com.nexorape.safework.service.iam.application.internal.commandservices.AccountSecurityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

@RestController @RequestMapping("/api/v1")
public class AccountSecurityController {
    private final AccountSecurityService service;
    public AccountSecurityController(AccountSecurityService service) { this.service=service; }
    public record RequestReset(@NotBlank @Email @Size(max=254) String emailAddress) {}
    public record ConfirmReset(@NotBlank @Email @Size(max=254) String emailAddress,
            @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String code,@NotNull String password) {
        @Override public String toString() { return "ConfirmReset[redacted]"; }
    }
    public record ConfirmVerification(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String code) {
        @Override public String toString() { return "ConfirmVerification[redacted]"; }
    }
    @PostMapping("/authentication/password-reset/request") @ResponseStatus(HttpStatus.ACCEPTED) @SecurityRequirements
    public void requestReset(@Valid @RequestBody RequestReset request) { service.requestReset(request.emailAddress()); }
    @PostMapping("/authentication/password-reset/confirm") @ResponseStatus(HttpStatus.NO_CONTENT) @SecurityRequirements
    public void confirmReset(@Valid @RequestBody ConfirmReset request) { service.confirmReset(request.emailAddress(),request.code(),request.password()); }
    @GetMapping("/users/me/email-verification")
    public AccountSecurityService.VerificationStatus status() { return service.status(); }
    @PostMapping("/users/me/email-verification/request") @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestVerification() { service.requestVerification(); }
    @PostMapping("/users/me/email-verification/confirm")
    public AccountSecurityService.VerificationStatus confirmVerification(@Valid @RequestBody ConfirmVerification request) {
        return service.confirmVerification(request.code());
    }
}
