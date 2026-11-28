package com.nexorape.safework.service.notificationmanagement.interfaces.rest;
import com.nexorape.safework.service.notificationmanagement.application.internal.commandservices.PushDeviceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
@RestController @RequestMapping("/api/v1/notifications")
public class PushDeviceController {
    private final PushDeviceService service;
    public PushDeviceController(PushDeviceService service) { this.service=service; }
    public record Device(@NotBlank @Size(min=20,max=4096) String token) { @Override public String toString(){return "Device[redacted]";} }
    public record Status(boolean available) {}
    @GetMapping("/push-status") public Status status() { return new Status(service.available()); }
    @PutMapping("/push-device") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@Valid @RequestBody Device device) { service.register(device.token()); }
    @DeleteMapping("/push-device") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@Valid @RequestBody Device device) { service.remove(device.token()); }
}
