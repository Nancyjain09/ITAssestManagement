package com.lms.demo.controller;

import com.lms.demo.model.*;
import com.lms.demo.service.AssetIssueService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 *
 * Endpoints:
 *  - POST  /api/issues                      -> report issue (employee/admin)
 *  - POST  /api/issues/{id}/note            -> admin add/update note
 *  - POST  /api/issues/{id}/status          -> admin change status (keeps asset state in sync)
 *  - GET   /api/issues/{id}                 -> get single issue
 *  - GET   /api/issues/asset/{assetId}      -> list issues for asset
 *  - GET   /api/issues/asset/{assetId}/open -> list "open" issues for asset (not RESOLVED)
 *  - GET   /api/issues/status/{status}      -> list by status
 *  - GET   /api/issues/urgency/{urgency}    -> list by urgency
 *
 
 */
@RestController
@RequestMapping("/api/issues")
@RequiredArgsConstructor
@Slf4j
public class AssetIssueController {

    private final AssetIssueService issueService;

    // -----------------------------
    // Report issue (Employee/Admin)
    // -----------------------------

    /**
     * Example JSON body:
     * {
     *   "assetId": 33,
     *   "reporterId": 5,
     *   "issueType": "HARDWARE",
     *   "urgency": "HIGH",
     *   "description": "Laptop won't boot"
     * }
     */
    @PostMapping
    public ResponseEntity<?> report(@RequestBody ReportIssuePayload body) {
        try {
            IssueType type = IssueType.valueOf(body.getIssueType().toUpperCase());
            IssueUrgency urgency = IssueUrgency.valueOf(body.getUrgency().toUpperCase());

            AssetIssue saved = issueService.reportIssue(
                    body.getAssetId(),
                    body.getReporterId(),
                    type,
                    urgency,
                    body.getDescription()
            );
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException | IllegalStateException e) {
            // "Asset not found", "Reporter not found", "You can report only for assets assigned to you", etc.
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // -----------------------------
    // Admin actions
    // -----------------------------

    /**
     * Admin adds/updates a short note.
     * Example: POST /api/issues/10/note?adminId=1
     * Body: { "note": "Sent to vendor for diagnosis" }
     */
    @PostMapping("/{id}/note")
    public ResponseEntity<?> addOrUpdateNote(@PathVariable Long id,
                                             @RequestParam Long adminId,
                                             @RequestBody NotePayload body) {
        try {
            return ResponseEntity.ok(issueService.addOrUpdateAdminNote(id, adminId, body.getNote()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Admin changes issue status.
     * Example: POST /api/issues/10/status?adminId=1
     * Body: { "newStatus": "IN_REPAIR", "adminNote": "Motherboard issue" }
     */
    @PostMapping("/{id}/status")
    public ResponseEntity<?> changeStatus(@PathVariable Long id,
                                          @RequestParam Long adminId,
                                          @RequestBody ChangeStatusPayload body) {
        try {
            IssueStatus status = IssueStatus.valueOf(body.getNewStatus().toUpperCase());
            return ResponseEntity.ok(
                    issueService.changeIssueStatus(id, adminId, status, body.getAdminNote())
            );
        } catch (IllegalArgumentException | IllegalStateException e) {
            // "Only ADMIN...", "Issue not found", invalid enum, etc.
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // -----------------------------
    // Queries
    // -----------------------------

    @GetMapping("/{id}")
    public ResponseEntity<?> getOne(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(issueService.getIssue(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Issue not found");
        }
    }

    @GetMapping("/asset/{assetId}")
    public ResponseEntity<?> listForAsset(@PathVariable Long assetId) {
        try {
            return ResponseEntity.ok(issueService.listIssuesForAsset(assetId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // "Asset not found"
        }
    }

    @GetMapping("/asset/{assetId}/open")
    public ResponseEntity<?> listOpenForAsset(@PathVariable Long assetId) {
        try {
            return ResponseEntity.ok(issueService.listOpenIssuesForAsset(assetId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> listByStatus(@PathVariable String status) {
        try {
            IssueStatus st = IssueStatus.valueOf(status.toUpperCase());
            return ResponseEntity.ok(issueService.listIssuesByStatus(st));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    "Invalid status. Use UNDER_INVESTIGATION, IN_REPAIR, RESOLVED, or NOT_REPAIRABLE."
            );
        }
    }

    @GetMapping("/urgency/{urgency}")
    public ResponseEntity<?> listByUrgency(@PathVariable String urgency) {
        try {
            IssueUrgency ur = IssueUrgency.valueOf(urgency.toUpperCase());
            return ResponseEntity.ok(issueService.listIssuesByUrgency(ur));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid urgency. Use LOW, MEDIUM, or HIGH.");
        }
    }

    // -----------------------------
    // Payloads (simple inner classes)
    // -----------------------------

    @Data
    public static class ReportIssuePayload {
        private Long assetId;
        private Long reporterId;
        private String issueType;   // HARDWARE, SOFTWARE, PERFORMANCE, OTHER
        private String urgency;     // LOW, MEDIUM, HIGH
        private String description;
    }

    @Data
    public static class NotePayload {
        private String note;
    }

    @Data
    public static class ChangeStatusPayload {
        private String newStatus;   // UNDER_INVESTIGATION, IN_REPAIR, RESOLVED, NOT_REPAIRABLE
        private String adminNote;   // optional
    }
}
