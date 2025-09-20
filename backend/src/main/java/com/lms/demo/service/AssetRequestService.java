package com.lms.demo.service;

import com.lms.demo.model.*;
import com.lms.demo.repository.AssetRepository;
import com.lms.demo.repository.AssetRequestRepository;
import com.lms.demo.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;


@Service
@RequiredArgsConstructor
@Slf4j
public class AssetRequestService {

    private final AssetRequestRepository requestRepo;
    private final AssetRepository assetRepo;
    private final UserRepository userRepo;

    // ---------------------------------------------------------
    // Employee actions
    // ---------------------------------------------------------

    /**
     * Employee submits a new asset request.
     */
    @Transactional
    public AssetRequest submitRequest(Long requesterId, AssetType assetType, String justification) {
        if (assetType == null) {
            throw new IllegalArgumentException("Asset type is required");
        }
        if (justification == null || justification.isBlank()) {
            throw new IllegalArgumentException("Justification is required");
        }

        User requester = userRepo.findById(requesterId)
                .orElseThrow(() -> new IllegalArgumentException("Requester not found"));

        AssetRequest req = AssetRequest.builder()
                .requester(requester)
                .assetType(assetType)
                .justification(justification.trim())
                .status(RequestStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AssetRequest saved = requestRepo.save(req);
        log.info("Request submitted: id={}, requesterId={}, type={}", saved.getId(), requesterId, assetType);
        return saved;
    }

    /**
     * Employee cancels their own PENDING request.
     */
    @Transactional
    public AssetRequest cancelOwnRequest(Long requestId, Long requesterId) {
        AssetRequest req = getRequestOrThrow(requestId);

        if (!req.getRequester().getId().equals(requesterId)) {
            throw new IllegalStateException("You can cancel only your own requests");
        }
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be cancelled");
        }

        req.setStatus(RequestStatus.CANCELLED);
        req.setUpdatedAt(LocalDateTime.now());
        log.info("Request cancelled: id={}, by requesterId={}", requestId, requesterId);
        return req;
    }

    /**
     * List all requests of a specific employee.
     */
    @Transactional(readOnly = true)
    public List<AssetRequest> listMyRequests(Long requesterId) {
        User requester = userRepo.findById(requesterId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return requestRepo.findByRequester(requester);
    }

    // ---------------------------------------------------------
    // Admin actions
    // ---------------------------------------------------------

    private void ensureAdmin(Long actingUserId) {
        User admin = userRepo.findById(actingUserId)
                .orElseThrow(() -> new IllegalArgumentException("Acting user not found"));
        if (admin.getRole() != Role.ADMIN) {
            throw new IllegalStateException("Only ADMIN can perform this action");
        }
    }

    /**
     * Admin: list all PENDING requests (work queue).
     */
    @Transactional(readOnly = true)
    public List<AssetRequest> listPendingRequests(Long adminId) {
        ensureAdmin(adminId);
        return requestRepo.findByStatus(RequestStatus.PENDING);
    }

    /**
     * Admin: approve a PENDING request (no assignment yet).
     */
    @Transactional
    public AssetRequest approveRequest(Long requestId, Long adminId, String adminNote) {
        ensureAdmin(adminId);

        AssetRequest req = getRequestOrThrow(requestId);
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be approved");
        }

        req.setStatus(RequestStatus.APPROVED);
        if (adminNote != null && !adminNote.isBlank()) {
            req.setAdminNote(adminNote.trim());
        }
        req.setUpdatedAt(LocalDateTime.now());

        log.info("Request approved: id={}, by adminId={}", requestId, adminId);
        return req;
    }

    /**
     * Admin: reject a PENDING request with a reason.
     */
    @Transactional
    public AssetRequest rejectRequest(Long requestId, Long adminId, String reason) {
        ensureAdmin(adminId);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }

        AssetRequest req = getRequestOrThrow(requestId);
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be rejected");
        }

        req.setStatus(RequestStatus.REJECTED);
        req.setAdminNote(reason.trim());
        req.setUpdatedAt(LocalDateTime.now());

        log.info("Request rejected: id={}, by adminId={}, reason={}", requestId, adminId, reason);
        return req;
    }

    /**
     * Admin: fulfill an APPROVED request by assigning an AVAILABLE asset to the requester.
     * - Sets asset to ASSIGNED and records assignedAt
     * - Marks request as FULFILLED and links the asset
     */
    @Transactional
    public AssetRequest fulfillApprovedRequest(Long requestId, Long adminId, Long assetId) {
        ensureAdmin(adminId);

        AssetRequest req = getRequestOrThrow(requestId);
        if (req.getStatus() != RequestStatus.APPROVED) {
            throw new IllegalStateException("Request must be APPROVED before fulfillment");
        }

        Asset asset = assetRepo.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset not found"));

        if (asset.getStatus() != AssetStatus.AVAILABLE) {
            throw new IllegalStateException("Asset not available");
        }

        // Assign asset to requester
        asset.setAssignedTo(req.getRequester());
        asset.setAssignedAt(LocalDateTime.now());
        asset.setStatus(AssetStatus.ASSIGNED);

        // Link to request
        req.setFulfilledAsset(asset);
        req.setStatus(RequestStatus.FULFILLED);
        req.setUpdatedAt(LocalDateTime.now());

        log.info("Request fulfilled: requestId={}, assetId={}, requesterId={}",
                requestId, assetId, req.getRequester().getId());

        return req; // both managed, changes flushed on commit
    }

    // ---------------------------------------------------------
    // Utility / Queries
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public List<AssetRequest> listByStatus(RequestStatus status) {
        return requestRepo.findByStatus(status);
    }

    private AssetRequest getRequestOrThrow(Long id) {
        return requestRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Request not found"));
    }
}
