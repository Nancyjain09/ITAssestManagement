package com.lms.demo.controller;

import com.lms.demo.model.Asset;
import com.lms.demo.model.AssetStatus;
import com.lms.demo.model.AssetType;
import com.lms.demo.service.AssetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Beginner-friendly Asset REST controller.
 * - Uses simple request bodies and query params
 * - Delegates validation/error messages to AssetService
 * - Returns clear messages on common errors (handled here for now)
 *
 * NOTE on enums:
 *   For AssetType and AssetStatus, pass UPPER-CASE strings, e.g. "LAPTOP", "AVAILABLE".
 */
@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
@Slf4j
public class AssetController {

    private final AssetService assetService;

    // -----------------------------
    // Create / Read / Update / Delete
    // -----------------------------

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Asset asset) {
        try {
            Asset saved = assetService.addAsset(asset);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // e.g., "Invalid serial number"
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(assetService.getAssetById(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Asset not found");
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateBasics(@PathVariable Long id, @RequestBody Asset input) {
        try {
            Asset updated = assetService.updateAssetBasics(id, input);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // "Serial number already exists", etc.
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        try {
            assetService.deleteAsset(id);
            return ResponseEntity.ok("Asset deleted");
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage()); // "Cannot delete: asset is currently assigned"
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Asset not found");
        }
    }

    // -----------------------------
    // Assignment actions
    // -----------------------------

    @PostMapping("/{id}/assign")
    public ResponseEntity<?> assign(@PathVariable Long id, @RequestParam Long userId) {
        try {
            return ResponseEntity.ok(assetService.assignAssetToUser(id, userId));
        } catch (IllegalStateException | IllegalArgumentException e) {
            // "Asset not available", "User not found", etc.
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{id}/return")
    public ResponseEntity<?> returnAsset(@PathVariable Long id, @RequestParam(required = false) String note) {
        try {
            return ResponseEntity.ok(assetService.returnAssignedAsset(id, note));
        } catch (IllegalStateException | IllegalArgumentException e) {
            // "Asset is not assigned", "Asset not found"
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // -----------------------------
    // Lifecycle / Maintenance
    // -----------------------------

    @PostMapping("/{id}/in-repair")
    public ResponseEntity<?> markInRepair(@PathVariable Long id, @RequestParam(required = false) String note) {
        try {
            return ResponseEntity.ok(assetService.markAssetInRepair(id, note));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{id}/repaired")
    public ResponseEntity<?> markRepaired(@PathVariable Long id, @RequestParam(required = false) String note) {
        try {
            return ResponseEntity.ok(assetService.markAssetRepaired(id, note));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{id}/retire")
    public ResponseEntity<?> retire(@PathVariable Long id, @RequestParam(required = false) String note) {
        try {
            return ResponseEntity.ok(assetService.retireAsset(id, note));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // -----------------------------
    // Lists / Filters
    // -----------------------------

    @GetMapping
    public ResponseEntity<List<Asset>> listAll() {
        return ResponseEntity.ok(assetService.getAllAssets());
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> listByStatus(@PathVariable String status) {
        try {
            AssetStatus st = AssetStatus.valueOf(status.toUpperCase());
            return ResponseEntity.ok(assetService.getAssetsByStatus(st));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid status. Use AVAILABLE, ASSIGNED, IN_REPAIR, or RETIRED.");
        }
    }

    @GetMapping("/available")
    public ResponseEntity<?> listAvailableByType(@RequestParam String type) {
        try {
            AssetType t = AssetType.valueOf(type.toUpperCase());
            return ResponseEntity.ok(assetService.getAvailableAssetsByType(t));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid asset type. Use LAPTOP, DESKTOP, SERVER, MONITOR, SOFTWARE, OTHER.");
        }
    }

    @GetMapping("/assigned/{userId}")
    public ResponseEntity<List<Asset>> listByAssignee(@PathVariable Long userId) {
        return ResponseEntity.ok(assetService.getAssetsAssignedToUser(userId));
    }
}
