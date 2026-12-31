package com.samayahr.service;

import com.cloudinary.Cloudinary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Service
public class CloudinaryService {

    private final Cloudinary cloudinary;
    private final boolean configured;

    public CloudinaryService(
            @Value("${cloudinary.cloud-name}") String cloudName,
            @Value("${cloudinary.api-key}")    String apiKey,
            @Value("${cloudinary.api-secret}") String apiSecret) {

        Map<String, String> config = new HashMap<>();
        config.put("cloud_name", cloudName);
        config.put("api_key",    apiKey);
        config.put("api_secret", apiSecret);
        config.put("secure",     "true");
        this.configured = cloudName != null && !cloudName.isBlank()
                && apiKey != null && !apiKey.isBlank()
                && apiSecret != null && !apiSecret.isBlank();

        this.cloudinary = new Cloudinary(config);
    }

    public boolean isConfigured() {
        return configured;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> uploadToFolder(MultipartFile file, String folder,
                                               String resourceType,
                                               boolean privateAsset) throws IOException {
        if (!configured) {
            throw new IllegalStateException("Cloudinary storage is not configured.");
        }
        if (folder == null || folder.isBlank() || folder.startsWith("/")
                || folder.contains("..") || folder.contains("\\")) {
            throw new IllegalArgumentException("Invalid storage folder.");
        }
        if (!"image".equals(resourceType) && !"raw".equals(resourceType)) {
            throw new IllegalArgumentException("Unsupported Cloudinary resource type.");
        }

        Map<String, Object> options = new HashMap<>();
        options.put("folder", folder);
        options.put("resource_type", resourceType);
        options.put("type", privateAsset ? "authenticated" : "upload");
        options.put("use_filename", false);
        options.put("unique_filename", true);
        options.put("overwrite", false);
        if ("image".equals(resourceType)) {
            // Cloudinary's upload API expects its transformation DSL here.
            // Passing a Java Map is stringified as {width=1600, ...} by the SDK,
            // which Cloudinary rejects as an invalid transformation component.
            options.put("transformation", "c_limit,w_1600,h_1600,q_auto");
        }
        return (Map<String, Object>) cloudinary.uploader().upload(file.getBytes(), options);
    }

    public Cloudinary getCloudinary() {
        return this.cloudinary;
    }

    /** Build a signed Cloudinary delivery URL from server-owned file metadata. */
    public String signedDeliveryUrl(String publicId, String resourceType, String accessType, String format) {
        if (!configured) throw new IllegalStateException("Cloudinary storage is not configured.");
        if (publicId == null || publicId.isBlank()) throw new IllegalArgumentException("Cloudinary public ID is required.");
        if (!"image".equals(resourceType) && !"raw".equals(resourceType))
            throw new IllegalArgumentException("Unsupported Cloudinary resource type.");
        if (!"upload".equals(accessType) && !"authenticated".equals(accessType))
            throw new IllegalArgumentException("Unsupported Cloudinary access type.");
        com.cloudinary.Url url = cloudinary.url().resourceType(resourceType).type(accessType)
                .publicId(publicId).secure(true).signed(true);
        if ("image".equals(resourceType) && format != null && !format.isBlank()) url.format(format);
        return url.generate();
    }

    public byte[] downloadDeliveryUrl(String deliveryUrl, long maximumBytes) throws IOException {
        if (deliveryUrl == null || !deliveryUrl.startsWith("https://res.cloudinary.com/"))
            throw new IllegalArgumentException("Invalid Cloudinary delivery URL.");
        java.net.HttpURLConnection connection = (java.net.HttpURLConnection) new java.net.URL(deliveryUrl).openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(30_000);
        connection.setInstanceFollowRedirects(true);
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IOException("Cloudinary returned HTTP " + status);
            long length = connection.getContentLengthLong();
            if (length > maximumBytes) throw new IOException("Cloudinary file exceeds the permitted size.");
            try (java.io.InputStream input = connection.getInputStream(); java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                long total = 0;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > maximumBytes) throw new IOException("Cloudinary file exceeds the permitted size.");
                    output.write(buffer, 0, read);
                }
                if (total == 0) throw new IOException("Cloudinary returned an empty file.");
                return output.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  MAIN UPLOAD METHOD
    //  ✅ FIXED: PDFs use resource_type=raw so browser can open them correctly.
    //  Old code used resource_type=auto or image which caused:
    //  "We can't open this file" when clicking View/Download on a PDF.
    //
    //  How Cloudinary resource types work:
    //  - resource_type=image → serves as image, browser can't render as PDF
    //  - resource_type=raw   → serves file as-is with correct content-type
    //  - resource_type=auto  → Cloudinary decides, sometimes wrong for PDFs
    //
    //  Rule we use:
    //  - PDF files  → resource_type=raw
    //  - Image files → resource_type=image
    // ─────────────────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public Map<String, Object> upload(MultipartFile file, String tenantCode,
                                       String folder) throws IOException {
        String fullFolder  = String.format("hrms/%s/%s", tenantCode, folder);
        String contentType = file.getContentType();
        boolean isPdf      = contentType != null && contentType.equals("application/pdf");

        Map<String, Object> options = new HashMap<>();
        options.put("folder",          fullFolder);
        options.put("resource_type",   isPdf ? "raw" : "image"); // ← KEY FIX
        options.put("use_filename",    true);
        options.put("unique_filename", true);
        options.put("overwrite",       false);

        return (Map<String, Object>) cloudinary.uploader()
                .upload(file.getBytes(), options);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  IMAGE-ONLY UPLOAD (profile photos, passport photos)
    //  Never call this for PDFs. Only for confirmed image/* content-type.
    // ─────────────────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public Map<String, Object> uploadImage(MultipartFile file, String tenantCode,
                                            String folder) throws IOException {
        String fullFolder = String.format("hrms/%s/%s", tenantCode, folder);

        Map<String, Object> options = new HashMap<>();
        options.put("folder",          fullFolder);
        options.put("resource_type",   "image");
        options.put("use_filename",    true);
        options.put("unique_filename", true);
        options.put("overwrite",       false);
        options.put("transformation",  "c_limit,w_1200,h_1200,q_auto");

        return (Map<String, Object>) cloudinary.uploader()
                .upload(file.getBytes(), options);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  RAW BYTES UPLOAD — EXISTING (used by PayrollService for PDF payslips)
    //  Caller provides full options map including resource_type.
    // ─────────────────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public Map<String, Object> uploadRawBytes(byte[] bytes,
                                               Map<String, Object> options)
            throws IOException {
        return (Map<String, Object>) cloudinary.uploader().upload(bytes, options);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  RAW BYTES UPLOAD — NEW (used by HrDocumentService for signed documents)
    // ─────────────────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public Map<String, Object> uploadRawBytes(byte[] bytes,
                                               String mimeType,
                                               String fileName,
                                               String tenantCode,
                                               String folder) throws IOException {
        boolean isPdf     = mimeType != null && mimeType.equals("application/pdf");
        String fullFolder = String.format("hrms/%s/%s", tenantCode, folder);
        String safeName   = (fileName != null)
                ? fileName.replaceAll("[^a-zA-Z0-9_\\-.]", "_").replaceAll("\\..*$", "")
                : "signed_" + System.currentTimeMillis();

        Map<String, Object> options = new HashMap<>();
        options.put("folder",          fullFolder);
        options.put("resource_type",   isPdf ? "raw" : "image");
        options.put("public_id",       safeName + "_" + System.currentTimeMillis());
        options.put("use_filename",    true);
        options.put("unique_filename", true);
        options.put("overwrite",       false);
        options.put("type", "authenticated");

        return (Map<String, Object>) cloudinary.uploader().upload(bytes, options);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  getSecureUrl — ✅ FIXED
    //
    //  Problem: When resource_type=raw, Cloudinary sometimes still returns
    //  a secure_url containing /image/upload/ instead of /raw/upload/.
    //  When the browser opens an /image/upload/ URL for a PDF, it gets
    //  served as an image content-type and shows "We can't open this file".
    //
    //  Fix: If Cloudinary stored it as "raw" but gave an /image/upload/ URL,
    //  replace the path segment so the URL is correct.
    // ─────────────────────────────────────────────────────────────────────────
    public String getSecureUrl(Map<String, Object> result) {
        String url          = (String) result.getOrDefault("secure_url", "");
        String resourceType = (String) result.getOrDefault("resource_type", "image");

        // Correct URL path for raw resources
        if ("raw".equals(resourceType) && url.contains("/image/upload/")) {
            url = url.replace("/image/upload/", "/raw/upload/");
        }

        return url;
    }

    public String getPublicId(Map<String, Object> result) {
        return (String) result.getOrDefault("public_id", "");
    }

    public String getFormat(Map<String, Object> result) {
        return (String) result.getOrDefault("format", "");
    }

    public Long getBytes(Map<String, Object> result) {
        Object bytes = result.get("bytes");
        if (bytes instanceof Integer) return ((Integer) bytes).longValue();
        if (bytes instanceof Long)    return (Long) bytes;
        return 0L;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  DELETE — ✅ FIXED
    //
    //  Problem: Old code always used resource_type=auto or image.
    //  PDFs are stored as resource_type=raw, so image delete silently failed.
    //  The file stayed in Cloudinary even after employee deleted from UI.
    //
    //  Fix: Try raw delete first (covers PDFs), fall back to image (covers JPG/PNG).
    // ─────────────────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public Map<String, Object> delete(String publicId) throws IOException {
        // Step 1: Try raw delete — covers PDFs uploaded with resource_type=raw
        try {
            Map<String, Object> rawOpts = new HashMap<>();
            rawOpts.put("resource_type", "raw");
            Map<String, Object> rawResult = (Map<String, Object>)
                    cloudinary.uploader().destroy(publicId, rawOpts);
            if ("ok".equals(rawResult.get("result"))) {
                return rawResult;
            }
        } catch (Exception ignored) { }

        // Step 2: Fall back to image delete — covers JPG/PNG
        Map<String, Object> imgOpts = new HashMap<>();
        imgOpts.put("resource_type", "image");
        return (Map<String, Object>) cloudinary.uploader().destroy(publicId, imgOpts);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> deleteRaw(String publicId) throws IOException {
        Map<String, Object> options = new HashMap<>();
        options.put("resource_type", "raw");
        return (Map<String, Object>) cloudinary.uploader().destroy(publicId, options);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> deleteImage(String publicId) throws IOException {
        Map<String, Object> options = new HashMap<>();
        options.put("resource_type", "image");
        return (Map<String, Object>) cloudinary.uploader().destroy(publicId, options);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> deleteAuthenticated(String publicId, String resourceType) throws IOException {
        if (!"image".equals(resourceType) && !"raw".equals(resourceType))
            throw new IllegalArgumentException("Unsupported Cloudinary resource type.");
        Map<String, Object> options = new HashMap<>();
        options.put("resource_type", resourceType);
        options.put("type", "authenticated");
        return (Map<String, Object>) cloudinary.uploader().destroy(publicId, options);
    }
}
