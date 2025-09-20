package com.lms.demo.service;

import com.lms.demo.model.*;
import com.lms.demo.repository.AssetIssueRepository;
import com.lms.demo.repository.AssetRepository;
import com.lms.demo.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Beginner-friendly service for handling Asset Issues:
 * - Employees can report issues for assets assigned to them
 * - Admins can add notes and change issue status
 * - (Optional but handy) When status changes, we keep the asset's status in sync
 *   - IN_REPAIR     -> asset becomes IN_REPAIR (and we unassign it)
 *   - RESOLVED      -> if asset was IN_REPAIR, it becomes AVAILABLE
 *   - NOT_REPAIRABLE-> asset becomes RETIRED
 *
 * Keep it simple. Clear validations. Plain exceptions with readable messages.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AssetIssueService {

    private final AssetIssueRepository issueRepo;
    private final AssetRepository assetRepo;
    private final UserRepository userRepo;

    // -----------------------------
    // Employee action: Report issue
    // -----------------------------

    /**
     * Employee (or Admin) reports an issue.
     * - EMPLOYEE can report only for an asset currently assigned to them.
     * - ADMIN can report for any asset.
     */
    @Transactional
    public AssetIssue reportIssue(Long assetId,
                                  Long reporterId,
                                  IssueType type,
                                  IssueUrgency urgency,
                                  String description) {

        if (type == null) throw new IllegalArgumentException("Issue type is required");
        if (urgency == null) throw new IllegalArgumentException("Urgency is required");
        if (description == null || description.isBlank())
            throw new IllegalArgumentException("Description is required");

        Asset asset = assetRepo.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset not found"));

        User reporter = userRepo.findById(reporterId)
                .orElseThrow(() -> new IllegalArgumentException("Reporter not found"));

        // Rule: Employees can only report for assets assigned to them
        if (reporter.getRole() == Role.EMPLOYEE) {
            if (asset.getAssignedTo() == null || !asset.getAssignedTo().getId().equals(reporterId)) {
                throw new IllegalStateException("You can report issues only for assets assigned to you");
            }
        }

        AssetIssue issue = AssetIssue.builder()
                .asset(asset)
                .reportedBy(reporter)
                .issueType(type)
                .urgency(urgency)
                .description(description.trim())
                .status(IssueStatus.UNDER_INVESTIGATION)
                .build();

        AssetIssue saved = issueRepo.save(issue);
        log.info("Issue reported: issueId={}, assetId={}, reporterId={}, type={}, urgency={}",
                saved.getId(), assetId, reporterId, type, urgency);

        return saved;
    }

    // -----------------------------
    // Admin actions
    // -----------------------------

    private void ensureAdmin(Long userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (user.getRole() != Role.ADMIN) {
            throw new IllegalStateException("Only ADMIN can perform this action");
        }
    }

    /**
     * Admin adds or updates a short note on the issue.
     */
    @Transactional
    public AssetIssue addOrUpdateAdminNote(Long issueId, Long adminId, String note) {
        ensureAdmin(adminId);

        if (note == null || note.isBlank()) {
            throw new IllegalArgumentException("Note is required");
        }

        AssetIssue issue = getIssue(issueId);
        issue.setAdminNote(note.trim());

        log.info("Admin note set: issueId={}, adminId={}", issueId, adminId);
        return issue;
    }

    /**
     * Admin changes issue status.
     * Optionally keeps the asset status in sync in a very simple way:
     * - IN_REPAIR:        asset.status = IN_REPAIR; asset is unassigned
     * - RESOLVED:         if asset.status == IN_REPAIR -> asset.status = AVAILABLE
     * - NOT_REPAIRABLE:   asset.status = RETIRED
     */
    @Transactional
    public AssetIssue changeIssueStatus(Long issueId, Long adminId, IssueStatus newStatus, String adminNote) {
        ensureAdmin(adminId);

        if (newStatus == null) throw new IllegalArgumentException("New status is required");

        AssetIssue issue = getIssue(issueId);
        Asset asset = issue.getAsset();

        // Update issue first
        issue.setStatus(newStatus);
        if (adminNote != null && !adminNote.isBlank()) {
            issue.setAdminNote(adminNote.trim());
        }

        // Keep asset's lifecycle consistent (simple rules)
        switch (newStatus) {
            case IN_REPAIR -> {
                // Unassign if needed, then mark IN_REPAIR
                if (asset.getAssignedTo() != null) {
                    asset.setAssignedTo(null);
                    asset.setAssignedAt(null);
                }
                asset.setStatus(AssetStatus.IN_REPAIR);
                log.info("Asset moved to IN_REPAIR due to issue: assetId={}, issueId={}", asset.getId(), issueId);
            }
            case RESOLVED -> {
                // If asset was in repair, make it available again
                if (asset.getStatus() == AssetStatus.IN_REPAIR) {
                    asset.setStatus(AssetStatus.AVAILABLE);
                    log.info("Asset moved to AVAILABLE after issue resolved: assetId={}, issueId={}",
                            asset.getId(), issueId);
                }
            }
            case NOT_REPAIRABLE -> {
                // Retire the asset
                if (asset.getAssignedTo() != null) {
                    asset.setAssignedTo(null);
                    asset.setAssignedAt(null);
                }
                asset.setStatus(AssetStatus.RETIRED);
                log.info("Asset retired due to NOT_REPAIRABLE issue: assetId={}, issueId={}",
                        asset.getId(), issueId);
            }
            case UNDER_INVESTIGATION -> {
                // No change in asset state
            }
        }

        log.info("Issue status changed: issueId={}, newStatus={}, adminId={}", issueId, newStatus, adminId);
        return issue;
    }

    // -----------------------------
    // Queries (simple lists)
    // -----------------------------

    @Transactional(readOnly = true)
    public AssetIssue getIssue(Long issueId) {
        return issueRepo.findById(issueId)
                .orElseThrow(() -> new IllegalArgumentException("Issue not found"));
    }

    @Transactional(readOnly = true)
    public List<AssetIssue> listIssuesForAsset(Long assetId) {
        // Validate asset exists (helps front-end errors be clearer)
        assetRepo.findById(assetId).orElseThrow(() -> new IllegalArgumentException("Asset not found"));
        return issueRepo.findByAsset_Id(assetId);
    }

    @Transactional(readOnly = true)
    public List<AssetIssue> listIssuesByStatus(IssueStatus status) {
        return issueRepo.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<AssetIssue> listIssuesByUrgency(IssueUrgency urgency) {
        return issueRepo.findByUrgency(urgency);
    }

    /**
     * Convenience: list "open" issues for an asset (i.e., not RESOLVED or NOT_REPAIRABLE).
     */
    @Transactional(readOnly = true)
    public List<AssetIssue> listOpenIssuesForAsset(Long assetId) {
        // We treat "open" as anything NOT equal to RESOLVED; caller can filter further if needed.
        return issueRepo.findByAsset_IdAndStatusNot(assetId, IssueStatus.RESOLVED);
    }
}
