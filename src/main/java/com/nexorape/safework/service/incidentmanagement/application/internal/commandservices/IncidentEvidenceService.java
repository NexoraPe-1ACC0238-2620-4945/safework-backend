package com.nexorape.safework.service.incidentmanagement.application.internal.commandservices;

import com.nexorape.safework.service.iam.application.internal.security.AccessPolicy;
import com.nexorape.safework.service.iam.domain.model.aggregates.User;
import com.nexorape.safework.service.incidentmanagement.domain.model.entities.IncidentEvidence;
import com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories.*;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
import java.nio.charset.StandardCharsets;

@Service
public class IncidentEvidenceService {
    public static final int MAX_BYTES=5*1024*1024;
    private final IncidentRepository incidents;
    private final IncidentEvidenceRepository evidence;
    private final AccessPolicy access;
    public IncidentEvidenceService(IncidentRepository incidents,IncidentEvidenceRepository evidence,AccessPolicy access) {
        this.incidents=incidents;this.evidence=evidence;this.access=access;
    }
    public record Metadata(String filename,String contentType,int size,Instant uploadedAt) {}
    public record Download(Metadata metadata,String data) {}
    public record Details(boolean canEdit,Metadata file) {}
    private Metadata metadata(IncidentEvidence file) {
        return new Metadata(file.getFilename(),file.getContentType(),file.getContent().length,file.getUploadedAt());
    }
    @Transactional(readOnly=true)
    public Details list(Long id) {
        var actor=access.mobile();
        var item=incidents.findVisible(id,actor.getCompanyId()).orElseThrow(ApiException::notFound);
        return new Details(canEdit(item,actor),evidence.findById(id).map(this::metadata).orElse(null));
    }
    @Transactional(readOnly=true)
    public Download download(Long id) {
        var actor=access.mobile();
        incidents.findVisible(id,actor.getCompanyId()).orElseThrow(ApiException::notFound);
        var file=evidence.findById(id).orElseThrow(ApiException::notFound);
        return new Download(metadata(file),Base64.getEncoder().encodeToString(file.getContent()));
    }
    @Transactional
    public Metadata upload(Long id,String filename,String contentType,String data) {
        var actor=access.mobile();editable(id,actor);
        byte[] bytes;
        try { bytes=Base64.getDecoder().decode(data); }
        catch(IllegalArgumentException ex) { throw ApiException.validation(); }
        if(bytes.length==0 || bytes.length>MAX_BYTES) throw new ApiException(413,"FILE_TOO_LARGE","Use a file of at most 5 MB.");
        String actual=detect(bytes);
        if(!actual.equals(contentType)) throw ApiException.validation();
        String safe=filename.strip();
        if(safe.isEmpty() || safe.length()>120 || safe.contains("/") || safe.contains("\\")
                || safe.codePoints().anyMatch(Character::isISOControl)) throw ApiException.validation();
        return metadata(evidence.saveAndFlush(new IncidentEvidence(id,safe,actual,bytes,actor.getId())));
    }
    @Transactional
    public void remove(Long id) {
        var actor=access.mobile();editable(id,actor);
        evidence.deleteById(id);
    }
    private void editable(Long id,User actor) {
        var item=incidents.lockByIdAndCompany(id,actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if(!canEdit(item,actor)) throw ApiException.forbidden();
    }
    private boolean canEdit(com.nexorape.safework.service.incidentmanagement.domain.model.aggregates.Incident item,User actor) {
        boolean responsible=access.has(actor,"EMPLOYER") && item.getAssignment()!=null
            && item.getAssignment().getUserId().equals(actor.getId());
        return item.getUserId().equals(actor.getId()) || responsible;
    }
    private String detect(byte[] bytes) {
        if(bytes.length>=8 && Arrays.equals(Arrays.copyOf(bytes,8),new byte[]{(byte)137,80,78,71,13,10,26,10})) return "image/png";
        if(bytes.length>=3 && bytes[0]==(byte)255 && bytes[1]==(byte)216 && bytes[2]==(byte)255) return "image/jpeg";
        if(bytes.length>=5 && new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-")) return "application/pdf";
        throw new ApiException(400,"UNSUPPORTED_FILE","Choose a JPEG, PNG or PDF file.");
    }
}
