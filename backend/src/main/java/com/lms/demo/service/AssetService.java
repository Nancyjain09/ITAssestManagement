package com.lms.demo.service;

import com.lms.demo.model.Asset;
import com.lms.demo.model.AssetStatus;
import com.lms.demo.model.AssetType;
import com.lms.demo.model.User;
import com.lms.demo.repository.AssetRepository;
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
public class AssetService {

    private final AssetRepository assetRepository;
    private final UserRepository userRepository;

    // -----------------------------
    // Create / Read / Update / Delete
    // -----------------------------

    @Transactional
    public Asset addAsset(Asset asset) {
        // Basic validations
        if (asset.getSerialNumber() == null || asset.getSerialNumber().isBlank()) {
            throw new IllegalArgumentException("Invalid serial number");
        }
        if (assetRepository.existsBySerialNumber(asset.getSerialNumber().trim())) {
            throw new IllegalArgumentException("Serial number already exists");
        }
        if (asset.getAssetType() == null) {
            throw new IllegalArgumentException("Asset type is required");
        }
        if (asset.getManufacturer() == null || asset.getManufacturer().isBlank()) {
            throw new IllegalArgumentException("Manufacturer is required");
        }
        if (asset.getModel() == null || asset.getModel().isBlank()) {
            throw new IllegalArgumentException("Model is required");
        }

        // Default status
        if (asset.getStatus() == null) {
            asset.setStatus(AssetStatus.AVAILABLE);
        }

        // If created as already assigned, verify the user and set timestamps
        if (asset.getAssignedTo() != null) {
            Long userId = asset.getAssignedTo().getId();
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("Assigned user not found"));
            asset.setAssignedTo(user);
            asset.setAssignedAt(LocalDateTime.now());
            asset.setStatus(AssetStatus.ASSIGNED);
        }

        Asset saved = assetRepository.save(asset);
        log.info("Asset created: id={}, serial={}", saved.getId(), saved.getSerialNumber());
        return saved;
    }

    @Transactional(readOnly = true)
    public Asset getAssetById(Long assetId) {
        return assetRepository.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset not found"));
    }

    @Transactional
    public Asset updateAssetBasics(Long assetId, Asset input) {
        Asset existing = getAssetById(assetId);

        // If serial is changing, keep it unique and non-empty
        if (input.getSerialNumber() != null) {
            String newSn = input.getSerialNumber().trim();
            if (newSn.isEmpty()) throw new IllegalArgumentException("Invalid serial number");
            if (!newSn.equalsIgnoreCase(existing.getSerialNumber())
                    && assetRepository.existsBySerialNumber(newSn)) {
                throw new IllegalArgumentException("Serial number already exists");
            }
            existing.setSerialNumber(newSn);
        }

        if (input.getAssetType() != null) existing.setAssetType(input.getAssetType());
        if (input.getManufacturer() != null) existing.setManufacturer(input.getManufacturer());
        if (input.getModel() != null) existing.setModel(input.getModel());
        if (input.getPurchaseDate() != null) existing.setPurchaseDate(input.getPurchaseDate());
        if (input.getWarrantyExpiry() != null) existing.setWarrantyExpiry(input.getWarrantyExpiry());
        if (input.getNotes() != null) existing.setNotes(input.getNotes());
        if (input.getSpecsJson() != null) existing.setSpecsJson(input.getSpecsJson());

        log.info("Asset updated: id={}", existing.getId());
        return existing; // managed entity auto-saved on tx commit
    }

    @Transactional
    public void deleteAsset(Long assetId) {
        Asset asset = getAssetById(assetId);
        if (asset.getStatus() == AssetStatus.ASSIGNED) {
            throw new IllegalStateException("Cannot delete: asset is currently assigned");
        }
        assetRepository.delete(asset);
        log.warn("Asset deleted: id={}", assetId);
    }

    // -----------------------------
    // Assignment actions
    // -----------------------------

    /**
     * Assign an AVAILABLE asset to a user.
     * Sets status=ASSIGNED and records assignedAt.
     */
    @Transactional
    public Asset assignAssetToUser(Long assetId, Long userId) {
        Asset asset = getAssetById(assetId);
        if (asset.getStatus() != AssetStatus.AVAILABLE) {
            throw new IllegalStateException("Asset not available");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        asset.setAssignedTo(user);
        asset.setAssignedAt(LocalDateTime.now());
        asset.setStatus(AssetStatus.ASSIGNED);

        log.info("Asset assigned: assetId={}, userId={}", assetId, userId);
        return asset;
    }

    /**
     * Return an ASSIGNED asset back to inventory.
     * Clears assignedTo/assignedAt and sets status=AVAILABLE.
     */
    @Transactional
    public Asset returnAssignedAsset(Long assetId, String returnNote) {
        Asset asset = getAssetById(assetId);
        if (asset.getStatus() != AssetStatus.ASSIGNED) {
            throw new IllegalStateException("Asset is not assigned");
        }

        asset.setAssignedTo(null);
        asset.setAssignedAt(null);
        asset.setStatus(AssetStatus.AVAILABLE);

        if (returnNote != null && !returnNote.isBlank()) {
            String prefix = (asset.getNotes() == null || asset.getNotes().isBlank()) ? "" : asset.getNotes() + " | ";
            asset.setNotes(prefix + "Return: " + returnNote);
        }

        log.info("Asset returned to inventory: id={}", assetId);
        return asset;
    }

    // -----------------------------
    // Maintenance / Lifecycle
    // -----------------------------

    @Transactional
    public Asset markAssetInRepair(Long assetId, String note) {
        Asset asset = getAssetById(assetId);

        // If assigned, auto-unassign first (keeps state consistent and simple)
        if (asset.getAssignedTo() != null) {
            asset.setAssignedTo(null);
            asset.setAssignedAt(null);
        }
        asset.setStatus(AssetStatus.IN_REPAIR);

        if (note != null && !note.isBlank()) {
            String prefix = (asset.getNotes() == null || asset.getNotes().isBlank()) ? "" : asset.getNotes() + " | ";
            asset.setNotes(prefix + "Maintenance: " + note);
        }

        log.info("Asset marked IN_REPAIR: id={}", assetId);
        return asset;
    }

    @Transactional
    public Asset markAssetRepaired(Long assetId, String note) {
        Asset asset = getAssetById(assetId);
        asset.setStatus(AssetStatus.AVAILABLE);

        if (note != null && !note.isBlank()) {
            String prefix = (asset.getNotes() == null || asset.getNotes().isBlank()) ? "" : asset.getNotes() + " | ";
            asset.setNotes(prefix + "Repaired: " + note);
        }

        log.info("Asset repaired and AVAILABLE: id={}", assetId);
        return asset;
    }

    @Transactional
    public Asset retireAsset(Long assetId, String note) {
        Asset asset = getAssetById(assetId);

        // If assigned, unassign before retiring
        if (asset.getAssignedTo() != null) {
            asset.setAssignedTo(null);
            asset.setAssignedAt(null);
        }
        asset.setStatus(AssetStatus.RETIRED);

        if (note != null && !note.isBlank()) {
            String prefix = (asset.getNotes() == null || asset.getNotes().isBlank()) ? "" : asset.getNotes() + " | ";
            asset.setNotes(prefix + "Retired: " + note);
        }

        log.info("Asset retired: id={}", assetId);
        return asset;
    }

    // -----------------------------
    // Queries (for dashboards/filters)
    // -----------------------------

    @Transactional(readOnly = true)
    public List<Asset> getAllAssets() {
        return assetRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Asset> getAssetsByStatus(AssetStatus status) {
        return assetRepository.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<Asset> getAvailableAssetsByType(AssetType type) {
        return assetRepository.findByAssetTypeAndStatus(type, AssetStatus.AVAILABLE);
    }

    @Transactional(readOnly = true)
    public List<Asset> getAssetsAssignedToUser(Long userId) {
        return assetRepository.findByAssignedTo_Id(userId);
    }
}
