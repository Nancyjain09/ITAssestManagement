package com.lms.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.lms.demo.model.Asset;
import com.lms.demo.model.AssetStatus;
import com.lms.demo.model.AssetType;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetRepository extends JpaRepository<Asset, Long> {

    // Check uniqueness
    boolean existsBySerialNumber(String serialNumber);

    // Find by status
    List<Asset> findByStatus(AssetStatus status);

    // Filter by type & status
    List<Asset> findByAssetTypeAndStatus(AssetType type, AssetStatus status);

    // Find by assigned employee
    List<Asset> findByAssignedTo_Id(Long userId);

    // Find by serial number
    Optional<Asset> findBySerialNumber(String serialNumber);
}
