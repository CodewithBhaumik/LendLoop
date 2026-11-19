package com.lendloop.admin;

import com.lendloop.complaint.ComplaintService;
import com.lendloop.deal.DealDtos;
import com.lendloop.listing.ListingDtos;
import com.lendloop.security.CurrentUser;
import com.lendloop.trust.TrustDtos;
import com.lendloop.trust.TrustSafetyService;
import com.lendloop.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administration API. Every endpoint needs the ADMIN role (see SecurityConfig); every decision
 * takes a written reason that is stored in the audit log.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record RoleRequest(@NotNull User.Role role, String reason) {
    }

    private final AdminService admin;
    private final TrustSafetyService trust;
    private final ComplaintService complaints;
    private final MaintenanceJob maintenance;
    private final CurrentUser currentUser;

    public AdminController(AdminService admin, TrustSafetyService trust, ComplaintService complaints, MaintenanceJob maintenance,
                           CurrentUser currentUser) {
        this.admin = admin;
        this.trust = trust;
        this.complaints = complaints;
        this.maintenance = maintenance;
        this.currentUser = currentUser;
    }

    // ---- overview and monitors ----

    @GetMapping("/overview")
    public StatsQueries.Overview overview() {
        return admin.overview();
    }

    @GetMapping("/users")
    public List<StatsQueries.UserRow> users() {
        return admin.users();
    }

    @GetMapping("/listings")
    public List<ListingDtos.Card> listings() {
        return admin.listings(currentUser.get());
    }

    @GetMapping("/deals")
    public DealDtos.Deals deals() {
        return admin.allDeals(currentUser.get());
    }

    @GetMapping("/payments")
    public List<DealDtos.PaymentDto> payments() {
        return admin.payments();
    }

    @GetMapping("/audit")
    public List<TrustDtos.AuditEntry> audit() {
        return admin.auditLog();
    }

    /** Runs the background housekeeping now (handy for demos). */
    @PostMapping("/maintenance/run")
    public MaintenanceJob.Summary runMaintenance() {
        return maintenance.run();
    }

    // ---- students ----

    @PostMapping("/users/{id}/verify")
    public ResponseEntity<Void> verify(@PathVariable Long id, @RequestBody TrustDtos.ReasonRequest request) {
        admin.verifyStudent(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{id}/reject-verification")
    public ResponseEntity<Void> rejectVerification(@PathVariable Long id, @RequestBody TrustDtos.ReasonRequest request) {
        admin.rejectVerification(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{id}/role")
    public ResponseEntity<Void> changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest request) {
        admin.changeRole(currentUser.get(), id, request.role(), request.reason());
        return ResponseEntity.noContent().build();
    }

    // ---- listings ----

    @PostMapping("/listings/{id}/remove")
    public ResponseEntity<Void> removeListing(@PathVariable Long id, @RequestBody TrustDtos.ReasonRequest request) {
        admin.removeListing(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/listings/{id}/restore")
    public ResponseEntity<Void> restoreListing(@PathVariable Long id, @RequestBody TrustDtos.ReasonRequest request) {
        admin.restoreListing(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    // ---- Trust & Safety ----

    @GetMapping("/trust/accounts")
    public List<TrustDtos.AccountRisk> accounts(@RequestParam(defaultValue = "true") boolean attentionOnly) {
        return trust.accounts(attentionOnly);
    }

    @PostMapping("/trust/scan")
    public TrustDtos.ScanResult scan() {
        return trust.scan();
    }

    @GetMapping("/trust/accounts/{userId}")
    public TrustSafetyService.AccountReview review(@PathVariable Long userId) {
        return trust.review(userId);
    }

    @PostMapping("/trust/accounts/{userId}/actions")
    public ResponseEntity<Void> act(@PathVariable Long userId, @Valid @RequestBody TrustDtos.ActionRequest request) {
        trust.act(currentUser.get(), userId, request.action(), request.reason(), request.days());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/trust/flags/{flagId}/dismiss")
    public ResponseEntity<Void> dismissFlag(@PathVariable Long flagId, @RequestBody TrustDtos.ReasonRequest request) {
        trust.dismissFlag(currentUser.get(), flagId, request.reason());
        return ResponseEntity.noContent().build();
    }

    // ---- disputes ----

    @GetMapping("/complaints")
    public List<ComplaintService.ComplaintDto> complaints() {
        return complaints.all();
    }

    @GetMapping("/complaints/{id}")
    public ComplaintService.CaseFile caseFile(@PathVariable Long id) {
        return complaints.caseFile(currentUser.get(), id);
    }

    @PostMapping("/complaints/{id}/review")
    public ResponseEntity<Void> startReview(@PathVariable Long id) {
        complaints.startReview(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/complaints/{id}/request-info")
    public ResponseEntity<Void> requestInfo(@PathVariable Long id, @RequestBody ComplaintService.NoteRequest request) {
        complaints.requestInfo(currentUser.get(), id, request.text());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/complaints/{id}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable Long id, @Valid @RequestBody ComplaintService.ResolveRequest request) {
        complaints.resolve(currentUser.get(), id, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/complaints/{id}/dismiss")
    public ResponseEntity<Void> dismiss(@PathVariable Long id, @RequestBody ComplaintService.NoteRequest request) {
        complaints.dismiss(currentUser.get(), id, request.text());
        return ResponseEntity.noContent().build();
    }
}
