package com.lms.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.lms.demo.model.AssetIssue;
import com.lms.demo.model.IssueStatus;
import com.lms.demo.model.IssueUrgency;

import java.util.List;

@Repository
public interface AssetIssueRepository extends JpaRepository<AssetIssue, Long> {

    // Find all issues for an asset
    List<AssetIssue> findByAsset_Id(Long assetId);

    // Find issues by status
    List<AssetIssue> findByStatus(IssueStatus status);

    // Find issues by urgency
    List<AssetIssue> findByUrgency(IssueUrgency urgency);

    // Find open issues for an asset
    List<AssetIssue> findByAsset_IdAndStatusNot(Long assetId, IssueStatus status);
}
