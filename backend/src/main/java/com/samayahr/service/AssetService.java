//package com.samayahr.service;
//
//import java.time.LocalDate;
//import java.util.List;
//import java.util.stream.Collectors;
//
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import com.samayahr.dto.request.AssetRequest;
//import com.samayahr.dto.response.AssetResponse;
//import com.samayahr.dto.response.AssetStatsResponse;
//import com.samayahr.entity.Asset;
//import com.samayahr.repository.AssetRepository;
//
//@Service
//public class AssetService {
//
//    @Autowired
//    private AssetRepository assetRepository;
//
//    @Transactional
//    public AssetResponse createAsset(AssetRequest request) {
//        if (assetRepository.findBySerialNumber(request.getSerialNumber()).isPresent()) {
//            throw new RuntimeException("Asset with serial number " + request.getSerialNumber() + " already exists");
//        }
//
//        Asset asset = new Asset();
//        asset.setEmployeeId(request.getEmployeeId());
//        asset.setEmployeeName(request.getEmployeeName());
//        asset.setDepartment(request.getDepartment());
//        asset.setDateIssued(LocalDate.parse(request.getDateJoining()));
//        asset.setAssetType(request.getAssetType());
//        asset.setMakeModel(request.getMakeModel());
//        asset.setSerialNumber(request.getSerialNumber());
//        asset.setAccessories(request.getAccessories());
//        asset.setCondition(request.getCondition());
//        
//        // Manually set timestamps
//        asset.setCreatedAt(LocalDate.now());
//        asset.setUpdatedAt(LocalDate.now());
//
//        Asset savedAsset = assetRepository.save(asset);
//        return convertToResponse(savedAsset);
//    }
//
//    public List<AssetResponse> getAllAssets() {
//        return assetRepository.findAll()
//                .stream()
//                .map(this::convertToResponse)
//                .collect(Collectors.toList());
//    }
//
//    public AssetResponse getAssetById(Long id) {
//        Asset asset = assetRepository.findById(id)
//                .orElseThrow(() -> new RuntimeException("Asset not found with id: " + id));
//        return convertToResponse(asset);
//    }
//
//    @Transactional
//    public AssetResponse updateAsset(Long id, AssetRequest request) {
//        Asset asset = assetRepository.findById(id)
//                .orElseThrow(() -> new RuntimeException("Asset not found with id: " + id));
//
//        if (!asset.getSerialNumber().equals(request.getSerialNumber())) {
//            if (assetRepository.findBySerialNumber(request.getSerialNumber()).isPresent()) {
//                throw new RuntimeException("Asset with serial number " + request.getSerialNumber() + " already exists");
//            }
//        }
//
//        asset.setEmployeeId(request.getEmployeeId());
//        asset.setEmployeeName(request.getEmployeeName());
//        asset.setDepartment(request.getDepartment());
//        asset.setDateIssued(LocalDate.parse(request.getDateJoining()));
//        asset.setAssetType(request.getAssetType());
//        asset.setMakeModel(request.getMakeModel());
//        asset.setSerialNumber(request.getSerialNumber());
//        asset.setAccessories(request.getAccessories());
//        asset.setCondition(request.getCondition());
//        
//        // Manually update timestamp
//        asset.setUpdatedAt(LocalDate.now());
//
//        Asset updatedAsset = assetRepository.save(asset);
//        return convertToResponse(updatedAsset);
//    }
//
//    @Transactional
//    public void deleteAsset(Long id) {
//        if (!assetRepository.existsById(id)) {
//            throw new RuntimeException("Asset not found with id: " + id);
//        }
//        assetRepository.deleteById(id);
//    }
//
//    @Transactional
//    public void deleteMultipleAssets(List<Long> ids) {
//        assetRepository.deleteAllById(ids);
//    }
//
//    public List<AssetResponse> searchAssets(String searchTerm, String assetType) {
//        List<Asset> assets;
//
//        if (assetType == null || assetType.equals("all")) {
//            if (searchTerm == null || searchTerm.isEmpty()) {
//                assets = assetRepository.findAll();
//            } else {
//                assets = assetRepository.searchAssets(searchTerm);
//            }
//        } else {
//            if (searchTerm == null || searchTerm.isEmpty()) {
//                assets = assetRepository.findByAssetType(assetType);
//            } else {
//                assets = assetRepository.searchAssetsByType(assetType, searchTerm);
//            }
//        }
//
//        return assets.stream()
//                .map(this::convertToResponse)
//                .collect(Collectors.toList());
//    }
//
//    public AssetStatsResponse getAssetStats() {
//        AssetStatsResponse stats = new AssetStatsResponse();
//        stats.setTotalAssets(assetRepository.count());
//        stats.setLaptops(assetRepository.countByAssetType("laptop"));
//        stats.setMobiles(assetRepository.countByAssetType("mobile"));
//        stats.setTablets(assetRepository.countByAssetType("tablet"));
//        stats.setSimCards(assetRepository.countByAssetType("sim"));
//        stats.setOthers(assetRepository.countByAssetType("other"));
//        return stats;
//    }
//
//    public List<AssetResponse> getAssetsByEmployeeId(String employeeId) {
//        List<Asset> assets = assetRepository.findByEmployeeId(employeeId);
//        return assets.stream()
//                .map(this::convertToResponse)
//                .collect(Collectors.toList());
//    }
//
//    private AssetResponse convertToResponse(Asset asset) {
//        AssetResponse response = new AssetResponse();
//        response.setId(asset.getId());
//        response.setEmployeeId(asset.getEmployeeId());
//        response.setEmployeeName(asset.getEmployeeName());
//        response.setDepartment(asset.getDepartment());
//        response.setDateIssued(asset.getDateIssued().toString());
//        response.setAssetType(asset.getAssetType());
//        response.setMakeModel(asset.getMakeModel());
//        response.setSerialNumber(asset.getSerialNumber());
//        response.setAccessories(asset.getAccessories());
//        response.setCondition(asset.getCondition());
//        return response;
//    }
//}

package com.samayahr.service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.samayahr.dto.request.AssetRequest;
import com.samayahr.dto.response.AssetResponse;
import com.samayahr.dto.response.AssetStatsResponse;
import com.samayahr.entity.Asset;
import com.samayahr.entity.User;
import com.samayahr.repository.AssetRepository;
import com.samayahr.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;

@Service
public class AssetService {

    @Autowired
    private AssetRepository assetRepository;
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Transactional
    public AssetResponse createAsset(AssetRequest request) {
        User actor = requireAssetManager();
        // Validate that serial number doesn't already exist
        if (assetRepository.findBySerialNumber(request.getSerialNumber()).isPresent()) {
            throw new RuntimeException("Asset with serial number " + request.getSerialNumber() + " already exists");
        }
        
        // Validate that the employee exists in the system
        User employee = accessibleEmployee(request.getEmployeeId(), actor);

        // Create new asset entity
        Asset asset = new Asset();
        asset.setEmployeeId(request.getEmployeeId());
        asset.setEmployeeName(employee.getFullName());
        asset.setDepartment(employee.getDepartment() != null ? employee.getDepartment() : "N/A");
        asset.setDateIssued(LocalDate.parse(request.getDateJoining()));
        asset.setAssetType(request.getAssetType());
        asset.setMakeModel(request.getMakeModel());
        asset.setSerialNumber(request.getSerialNumber());
        asset.setAccessories(request.getAccessories());
        asset.setCondition(request.getCondition());
        
        // Set timestamps
        asset.setCreatedAt(LocalDate.now());
        asset.setUpdatedAt(LocalDate.now());

        // Save to database
        Asset savedAsset = assetRepository.save(asset);
        
        // Verify it was actually saved
        if (savedAsset.getId() == null) {
            throw new RuntimeException("Failed to save asset to database");
        }
        
        return convertToResponse(savedAsset);
    }

    public List<AssetResponse> getAllAssets() {
        User actor = requireAssetManager();
        return assetRepository.findAll().stream()
                .filter(asset -> isAccessibleAsset(asset, actor))
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    public AssetResponse getAssetById(Long id) {
        User actor = requireAssetManager();
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Asset not found with id: " + id));
        requireAccessibleAsset(asset, actor);
        return convertToResponse(asset);
    }

    @Transactional
    public AssetResponse updateAsset(Long id, AssetRequest request) {
        User actor = requireAssetManager();
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Asset not found with id: " + id));
        requireAccessibleAsset(asset, actor);

        // Check if serial number is being changed and if new one already exists
        if (!asset.getSerialNumber().equals(request.getSerialNumber())) {
            if (assetRepository.findBySerialNumber(request.getSerialNumber()).isPresent()) {
                throw new RuntimeException("Asset with serial number " + request.getSerialNumber() + " already exists");
            }
        }

        // Validate employee exists
        User employee = accessibleEmployee(request.getEmployeeId(), actor);

        // Update asset fields
        asset.setEmployeeId(request.getEmployeeId());
        asset.setEmployeeName(employee.getFullName());
        asset.setDepartment(employee.getDepartment() != null ? employee.getDepartment() : "N/A");
        asset.setDateIssued(LocalDate.parse(request.getDateJoining()));
        asset.setAssetType(request.getAssetType());
        asset.setMakeModel(request.getMakeModel());
        asset.setSerialNumber(request.getSerialNumber());
        asset.setAccessories(request.getAccessories());
        asset.setCondition(request.getCondition());
        asset.setUpdatedAt(LocalDate.now());

        Asset updatedAsset = assetRepository.save(asset);
        return convertToResponse(updatedAsset);
    }

    @Transactional
    public void deleteAsset(Long id) {
        User actor = requireAssetManager();
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Asset not found with id: " + id));
        requireAccessibleAsset(asset, actor);
        assetRepository.delete(asset);
    }

    @Transactional
    public void deleteMultipleAssets(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new RuntimeException("No asset IDs provided for deletion");
        }
        User actor = requireAssetManager();
        List<Asset> assets = assetRepository.findAllById(ids);
        if (assets.size() != ids.stream().distinct().count())
            throw new RuntimeException("One or more assets were not found");
        assets.forEach(asset -> requireAccessibleAsset(asset, actor));
        assetRepository.deleteAllById(ids);
    }

    public List<AssetResponse> searchAssets(String searchTerm, String assetType) {
        User actor = requireAssetManager();
        List<Asset> assets;

        if (assetType == null || assetType.equals("all")) {
            if (searchTerm == null || searchTerm.isEmpty()) {
                assets = assetRepository.findAll();
            } else {
                assets = assetRepository.searchAssets(searchTerm);
            }
        } else {
            if (searchTerm == null || searchTerm.isEmpty()) {
                assets = assetRepository.findByAssetType(assetType);
            } else {
                assets = assetRepository.searchAssetsByType(assetType, searchTerm);
            }
        }

        return assets.stream()
                .filter(asset -> isAccessibleAsset(asset, actor))
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    public AssetStatsResponse getAssetStats() {
        User actor = requireAssetManager();
        List<Asset> assets = assetRepository.findAll().stream()
                .filter(asset -> isAccessibleAsset(asset, actor))
                .toList();
        AssetStatsResponse stats = new AssetStatsResponse();
        stats.setTotalAssets((long) assets.size());
        stats.setLaptops(countByType(assets, "laptop"));
        stats.setMobiles(countByType(assets, "mobile"));
        stats.setTablets(countByType(assets, "tablet"));
        stats.setSimCards(countByType(assets, "sim"));
        stats.setOthers(countByType(assets, "other"));
        return stats;
    }

    public List<AssetResponse> getAssetsByEmployeeId(String employeeId) {
        User actor = userService.getCurrentUser();
        User employee = accessibleEmployee(employeeId, actor);
        // Only return assets that actually exist in database
        List<Asset> assets = assetRepository.findByEmployeeId(String.valueOf(employee.getId()));
        return assets.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    private User requireAssetManager() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.GLOBAL_ADMIN)
            throw new AccessDeniedException("Asset administration access is required");
        if (actor.getRole() != User.Role.GLOBAL_ADMIN
                && (actor.getTenantCode() == null || actor.getCompanyId() == null))
            throw new AccessDeniedException("Company tenant context is missing");
        return actor;
    }

    private User accessibleEmployee(String employeeId, User actor) {
        final Long id;
        try {
            id = Long.valueOf(employeeId);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Employee ID must be valid");
        }
        User employee = userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + employeeId));
        if (actor.getRole() == User.Role.EMPLOYEE && !actor.getId().equals(employee.getId()))
            throw new AccessDeniedException("Employees can only access their own assets");
        if (!employeeAccessible(actor, employee))
            throw new AccessDeniedException("Employee is outside your company");
        return employee;
    }

    private boolean isAccessibleAsset(Asset asset, User actor) {
        try {
            User employee = userRepository.findByIdAndDeletedAtIsNull(Long.valueOf(asset.getEmployeeId())).orElse(null);
            return employee != null && employeeAccessible(actor, employee);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private boolean employeeAccessible(User actor, User employee) {
        return actor.getRole() == User.Role.GLOBAL_ADMIN
                || (java.util.Objects.equals(actor.getTenantCode(), employee.getTenantCode())
                    && java.util.Objects.equals(actor.getCompanyId(), employee.getCompanyId()));
    }

    private void requireAccessibleAsset(Asset asset, User actor) {
        if (!isAccessibleAsset(asset, actor))
            throw new AccessDeniedException("Asset is outside your company");
    }

    private long countByType(List<Asset> assets, String type) {
        return assets.stream().filter(asset -> type.equalsIgnoreCase(asset.getAssetType())).count();
    }

    private AssetResponse convertToResponse(Asset asset) {
        AssetResponse response = new AssetResponse();
        response.setId(asset.getId());
        response.setEmployeeId(asset.getEmployeeId());
        response.setEmployeeName(asset.getEmployeeName());
        response.setDepartment(asset.getDepartment());
        response.setDateIssued(asset.getDateIssued().toString());
        response.setAssetType(asset.getAssetType());
        response.setMakeModel(asset.getMakeModel());
        response.setSerialNumber(asset.getSerialNumber());
        response.setAccessories(asset.getAccessories());
        response.setCondition(asset.getCondition());
        return response;
    }
}
