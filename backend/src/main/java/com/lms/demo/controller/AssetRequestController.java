package com.lms.demo.controller;

import com.lms.demo.model.*;
import com.lms.demo.service.AssetRequestService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints:
 *  - POST   /api/requests                    -> submit (employee)
 *  - POST   /api/requests/{id}/cancel       -> cancel own PENDING request (employee)
 *  - GET    /api/requests/my                -> list my requests (employee)
 *  - GET    /api/requests/pending           -> list PENDING (admin)
 *  - POST   /api/requests/{id}/approve      -> approve (admin)
 *  - POST   /api/requests/{id}/reject       -> reject with reason (admin)
 *  - POST   /api/requests/{id}/fulfill      -> assign an AVAILABLE asset and mark FULFILLED (admin)
 *  - GET    /api/requests/status/{status}   -> list by status (all)
 *

 */
@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
@Slf4j
public class AssetRequestController {

    private final AssetRequestService requestService;

    // -----------------------------
    // Employee actions
    // -----------------------------

    /**
     * Submit a new request.
     * Example JSON body:
     * {
     *   "requesterId": 5,
     *   "assetType": "LAPTOP",
     *   "justification": "For development work"
     * }
     */
    @PostMapping
    public ResponseEntity<?> submit(@RequestBody SubmitRequestPayload body) {
        try {
            AssetType type = AssetType.valueOf(body.getAssetType().toUpperCase());
            AssetRequest req = requestService.submitRequest(body.getRequesterId(), type, body.getJustification());
            return ResponseEntity.ok(req);
        } catch (IllegalArgumentException e) {
            // covers invalid enum / missing fields / requester not found
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Cancel own PENDING request.
     * Example: POST /api/requests/12/cancel?requesterId=5
     */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable Long id, @RequestParam Long requesterId) {
        try {
            return ResponseEntity.ok(requestService.cancelOwnRequest(id, requesterId));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * List all requests of a user.
     * Example: GET /api/requests/my?requesterId=5
     */
    @GetMapping("/my")
    public ResponseEntity<?> myRequests(@RequestParam Long requesterId) {
        try {
            return ResponseEntity.ok(requestService.listMyRequests(requesterId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // "User not found"
        }
    }

    // -----------------------------
    // Admin actions
    // -----------------------------

    /**
     * Admin work queue: list all PENDING requests.
     * Example: GET /api/requests/pending?adminId=1
     */
    @GetMapping("/pending")
    public ResponseEntity<?> listPending(@RequestParam Long adminId) {
        try {
            return ResponseEntity.ok(requestService.listPendingRequests(adminId));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // "Only ADMIN..." or not found
        }
    }

    /**
     * Approve a PENDING request.
     * Example: POST /api/requests/12/approve?adminId=1&note=Approved
     */
    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable Long id,
                                     @RequestParam Long adminId,
                                     @RequestParam(required = false, name = "note") String adminNote) {
        try {
            return ResponseEntity.ok(requestService.approveRequest(id, adminId, adminNote));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Reject a PENDING request.
     * Example: POST /api/requests/12/reject?adminId=1&reason=Insufficient stock
     */
    @PostMapping("/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable Long id,
                                    @RequestParam Long adminId,
                                    @RequestParam String reason) {
        try {
            return ResponseEntity.ok(requestService.rejectRequest(id, adminId, reason));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Fulfill an APPROVED request by assigning an AVAILABLE asset.
     * Example: POST /api/requests/12/fulfill?adminId=1&assetId=33
     */
    @PostMapping("/{id}/fulfill")
    public ResponseEntity<?> fulfill(@PathVariable Long id,
                                     @RequestParam Long adminId,
                                     @RequestParam Long assetId) {
        try {
            return ResponseEntity.ok(requestService.fulfillApprovedRequest(id, adminId, assetId));
        } catch (IllegalStateException | IllegalArgumentException e) {
            // "Request must be APPROVED", "Asset not available", etc.
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // -----------------------------
    // Lists
    // -----------------------------

    /**
     * List requests by status.
     * Example: GET /api/requests/status/PENDING
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<?> listByStatus(@PathVariable String status) {
        try {
            RequestStatus st = RequestStatus.valueOf(status.toUpperCase());
            return ResponseEntity.ok(requestService.listByStatus(st));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid status. Use PENDING, APPROVED, REJECTED, FULFILLED, or CANCELLED.");
        }
    }

    // -----------------------------
    // Simple payloads (inner class to avoid extra files)
    // -----------------------------

    @Data
    public static class SubmitRequestPayload {
        private Long requesterId;
        private String assetType;   // e.g., LAPTOP
        private String justification;
    }
}
