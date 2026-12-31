package com.samayahr.service;

import java.io.IOException;
import java.util.Map;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class StorageCoordinator {
    public enum Access { PUBLIC, PRIVATE }

    private final CloudinaryService cloudinary;
    private final StoragePathResolver paths;
    private final FileValidationService validation;

    public StorageCoordinator(CloudinaryService cloudinary, StoragePathResolver paths,
                              FileValidationService validation) {
        this.cloudinary = cloudinary;
        this.paths = paths;
        this.validation = validation;
    }

    public UploadedAsset uploadCompanyFile(Long companyId, StoragePathResolver.Category category,
                                           MultipartFile file, long maxBytes, Access access)
            throws IOException {
        FileValidationService.ValidatedFile checked = validation.validate(file, maxBytes);
        String folder = paths.companyFolder(companyId, category);
        Map<String, Object> result = cloudinary.uploadToFolder(file, folder,
                checked.resourceType(), access == Access.PRIVATE);
        String publicId = cloudinary.getPublicId(result);
        String secureUrl = cloudinary.getSecureUrl(result);
        if (publicId == null || publicId.isBlank() || secureUrl == null || secureUrl.isBlank()) {
            throw new IllegalStateException("Cloudinary did not return a complete upload result.");
        }
        return new UploadedAsset(publicId, secureUrl, checked.safeName(), checked.mimeType(),
                checked.resourceType(), cloudinary.getBytes(result));
    }

    public void deleteAfterCommit(String publicId, String resourceType) {
        deleteAfterCommit(publicId, resourceType, "upload");
    }

    public void deleteAfterCommit(String publicId, String resourceType, String accessType) {
        if (publicId == null || publicId.isBlank()) return;
        Runnable cleanup = () -> {
            try {
                Map<String, Object> result = "authenticated".equals(accessType)
                        ? cloudinary.deleteAuthenticated(publicId, resourceType)
                        : "raw".equals(resourceType) ? cloudinary.deleteRaw(publicId) : cloudinary.deleteImage(publicId);
                if (!"ok".equals(result.get("result")) && !"not found".equals(result.get("result"))) {
                    org.slf4j.LoggerFactory.getLogger(StorageCoordinator.class)
                            .warn("Cloudinary cleanup did not complete for a replaced asset");
                }
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(StorageCoordinator.class)
                        .warn("Cloudinary cleanup failed for a replaced asset", e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { cleanup.run(); }
            });
        } else {
            cleanup.run();
        }
    }

    public record UploadedAsset(String publicId, String secureUrl, String originalFilename,
                                String mimeType, String resourceType, long sizeBytes) {}
}
