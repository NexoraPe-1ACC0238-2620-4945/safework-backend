package com.nexorape.safework.service.incidentmanagement.interfaces.rest;
import com.nexorape.safework.service.incidentmanagement.domain.model.commands.incident.*;
import com.nexorape.safework.service.incidentmanagement.domain.model.queries.incident.*;
import com.nexorape.safework.service.incidentmanagement.domain.services.*;
import com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident.*;
import com.nexorape.safework.service.incidentmanagement.interfaces.rest.transform.incidents.IncidentResourceFromEntityAssembler;
import com.nexorape.safework.service.iam.application.internal.security.AccessPolicy;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import jakarta.validation.Valid;
import java.util.List;
import com.nexorape.safework.service.incidentmanagement.application.internal.commandservices.IncidentActivityService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
@RestController @RequestMapping(value="/api/v1/incidents",produces=MediaType.APPLICATION_JSON_VALUE)
public class IncidentsController {
    private final IncidentCommandService commands; private final IncidentQueryService queries; private final AccessPolicy access;
    private final IncidentActivityService activity;
    public IncidentsController(IncidentCommandService commands,IncidentQueryService queries,AccessPolicy access,IncidentActivityService activity) {
        this.commands=commands;this.queries=queries;this.access=access;this.activity=activity;
    }
    public record AssigneeRequest(@NotNull @Positive Long assigneeId) {}
    public record TextRequest(@NotBlank @com.nexorape.safework.service.shared.interfaces.rest.validation.CodePointLength(max=4000) String text) {}
    public record ReturnRequest(@NotBlank @com.nexorape.safework.service.shared.interfaces.rest.validation.CodePointLength(max=2000) String reason) {}
    @PostMapping public ResponseEntity<IncidentResource> create(@Valid @RequestBody CreateIncidentResource resource) {
        var actor=access.mobile();
        var item=commands.handle(new CreateIncidentCommand(actor.getId(),actor.getCompanyId(),resource.title(),resource.description(),resource.location())).orElseThrow(ApiException::notFound);
        return ResponseEntity.status(201).body(IncidentResourceFromEntityAssembler.toResourceFromEntity(item));
    }
    @GetMapping public List<IncidentResource> list() { return queries.handle(new GetAllIncidentsQuery()).stream().map(IncidentResourceFromEntityAssembler::toResourceFromEntity).toList(); }
    @GetMapping("/{incidentId}") public IncidentResource detail(@PathVariable Long incidentId) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(queries.handle(new GetIncidentByIdQuery(incidentId)).orElseThrow(ApiException::notFound));
    }
    @PostMapping("/{incidentId}/start") public IncidentResource start(@PathVariable Long incidentId) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.handle(new StartIncidentProgressCommand(incidentId,access.mobile().getId())).orElseThrow(ApiException::notFound));
    }
    @PostMapping("/{incidentId}/close") public IncidentResource close(@PathVariable Long incidentId) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.handle(new CloseIncidentCommand(incidentId,access.mobile().getId())).orElseThrow(ApiException::notFound));
    }
    @PostMapping("/{incidentId}/reassign") public IncidentResource reassign(@PathVariable Long incidentId,@Valid @RequestBody AssigneeRequest resource) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.reassign(incidentId,resource.assigneeId()));
    }
    @PostMapping("/{incidentId}/resolution") public IncidentResource resolution(@PathVariable Long incidentId,@Valid @RequestBody TextRequest resource) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.submitResolution(incidentId,resource.text()));
    }
    @PostMapping("/{incidentId}/return") public IncidentResource returnResolution(@PathVariable Long incidentId,@Valid @RequestBody ReturnRequest resource) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.returnResolution(incidentId,resource.reason()));
    }
    @PostMapping("/{incidentId}/comments") public ResponseEntity<IncidentActivityResource> comment(@PathVariable Long incidentId,@Valid @RequestBody TextRequest resource) {
        return ResponseEntity.status(201).body(commands.comment(incidentId,resource.text()));
    }
    @GetMapping("/{incidentId}/assignees") public List<AssigneeOptionResource> assignees(@PathVariable Long incidentId,@RequestParam(defaultValue="0") int page) {
        return activity.assignees(incidentId,page);
    }
    @GetMapping("/{incidentId}/activity") public List<IncidentActivityResource> activity(@PathVariable Long incidentId,@RequestParam(defaultValue="0") int page) {
        return activity.list(incidentId,page);
    }
    @PatchMapping("/{incidentId}/document") public IncidentResource document(@PathVariable Long incidentId,@Valid @RequestBody UpdateIncidentDocumentResource resource) {
        return IncidentResourceFromEntityAssembler.toResourceFromEntity(commands.handle(new UpdateIncidentDocumentCommand(incidentId,resource.documentUrl())).orElseThrow(ApiException::notFound));
    }
    @GetMapping("/analytics") public IncidentAnalyticsResponse analytics() { return queries.getAnalytics(access.mobile().getCompanyId()); }
}
