package com.nexorape.safework.service.incidentmanagement.interfaces.rest;
import com.nexorape.safework.service.incidentmanagement.application.internal.commandservices.IncidentEvidenceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.List;

@RestController @RequestMapping("/api/v1/incidents/{incidentId}/evidence")
public class IncidentEvidenceController {
    private final IncidentEvidenceService service;
    public IncidentEvidenceController(IncidentEvidenceService service) { this.service=service; }
    public record Upload(@NotBlank @Size(max=120) String filename,
            @NotBlank @Pattern(regexp="image/jpeg|image/png|application/pdf") String contentType,
            @NotBlank @Size(max=6990508) String data) {
        @Override public String toString() { return "Upload[content redacted]"; }
    }
    @GetMapping public IncidentEvidenceService.Details list(@PathVariable Long incidentId) { return service.list(incidentId); }
    @GetMapping("/content") public IncidentEvidenceService.Download download(@PathVariable Long incidentId) { return service.download(incidentId); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public IncidentEvidenceService.Metadata upload(@PathVariable Long incidentId,@Valid @RequestBody Upload resource) {
        return service.upload(incidentId,resource.filename(),resource.contentType(),resource.data());
    }
    @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long incidentId) { service.remove(incidentId); }
}
