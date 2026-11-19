package com.lendloop.complaint;

import com.lendloop.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Reporting problems and following up on a case. */
@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaints;
    private final CurrentUser currentUser;

    public ComplaintController(ComplaintService complaints, CurrentUser currentUser) {
        this.complaints = complaints;
        this.currentUser = currentUser;
    }

    /** Multipart: a JSON part "complaint" and up to 5 "images". */
    @PostMapping(consumes = "multipart/form-data")
    public Map<String, Long> file(@Valid @RequestPart("complaint") ComplaintService.ComplaintRequest complaint,
                                  @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        return Map.of("id", complaints.file(currentUser.get(), complaint, images));
    }

    @GetMapping("/mine")
    public List<ComplaintService.ComplaintDto> mine() {
        return complaints.mine(currentUser.get());
    }

    @GetMapping("/{id}")
    public ComplaintService.CaseFile caseFile(@PathVariable Long id) {
        return complaints.caseFile(currentUser.get(), id);
    }

    @PostMapping(value = "/{id}/evidence", consumes = "multipart/form-data")
    public ResponseEntity<Void> addEvidence(@PathVariable Long id, @RequestParam(required = false) String statement,
                                            @RequestPart(value = "image", required = false) MultipartFile image) {
        complaints.addEvidence(currentUser.get(), id, statement, image);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/evidence/{evidenceId}/image")
    public ResponseEntity<Resource> evidenceImage(@PathVariable Long id, @PathVariable Long evidenceId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .body(complaints.evidenceImage(currentUser.get(), id, evidenceId));
    }
}
