package com.campuscare.service;

import com.campuscare.model.Attachment;
import com.campuscare.model.Grievance;
import com.campuscare.model.UploadType;
import com.campuscare.repository.AttachmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
public class FileStorageServiceImpl implements FileStorageService {

    private final Path fileStorageLocation;
    private final AttachmentRepository attachmentRepository;

    public FileStorageServiceImpl(
            @Value("${app.upload.dir:${upload.directory:uploads/}}") String uploadDir,
            AttachmentRepository attachmentRepository) {
        this.attachmentRepository = attachmentRepository;
        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.fileStorageLocation);
        } catch (IOException ex) {
            throw new RuntimeException("Could not create the upload directory at " + this.fileStorageLocation, ex);
        }
    }

    @Override
    public Attachment saveFile(MultipartFile file, String uploadType, Grievance grievance) {
        UploadType parsedType;
        try {
            parsedType = UploadType.valueOf(uploadType.toUpperCase().trim());
        } catch (Exception e) {
            parsedType = UploadType.STUDENT_EVIDENCE;
        }
        return saveFile(file, parsedType, grievance);
    }

    @Override
    public Attachment saveFile(MultipartFile file, UploadType uploadType, Grievance grievance) {
        if (file == null || file.isEmpty()) {
            return null;
        }

        String originalFileName = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "unnamed"));

        if (originalFileName.contains("..") || originalFileName.contains("/") || originalFileName.contains("\\")) {
            throw new IllegalArgumentException("Invalid file path sequence in filename.");
        }

        String detectedContentType = validateSupportedFile(file, originalFileName);
        // Sanitize base filename and prepend UUID to avoid collisions and path traversal.
        String safeBaseName = originalFileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String storedFileName = UUID.randomUUID().toString() + "_" + safeBaseName;

        try {
            Path targetLocation = this.fileStorageLocation.resolve(storedFileName).normalize();
            if (!targetLocation.startsWith(this.fileStorageLocation)) {
                throw new SecurityException("Invalid storage path.");
            }
            try (InputStream upload = file.getInputStream()) {
                Files.copy(upload, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            }

            Attachment attachment = new Attachment();
            attachment.setOriginalFileName(originalFileName);
            attachment.setStoredFileName(storedFileName);
            attachment.setFileType(detectedContentType);
            attachment.setFileSize(file.getSize());
            attachment.setUploadType(uploadType);
            attachment.setUploadedAt(LocalDateTime.now());
            attachment.setGrievance(grievance);

            return attachmentRepository.save(attachment);
        } catch (IOException ex) {
            throw new RuntimeException("Failed to store file " + storedFileName + " on disk.", ex);
        }
    }


    /** Validate file extension and its signature; never trust the browser-provided MIME type alone. */
    private String validateSupportedFile(MultipartFile file, String fileName) {
        String lowerName = fileName.toLowerCase(java.util.Locale.ROOT);
        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(8);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read the uploaded file.", ex);
        }

        if (lowerName.endsWith(".pdf")) {
            boolean valid = header.length >= 5 && header[0] == '%' && header[1] == 'P'
                    && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
            if (valid) return "application/pdf";
        } else if (lowerName.endsWith(".png")) {
            byte[] signature = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
            if (header.length == 8 && java.util.Arrays.equals(header, signature)) return "image/png";
        } else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            if (header.length >= 3 && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) return "image/jpeg";
        } else {
            throw new IllegalArgumentException("Only PDF, PNG, and JPEG files are allowed.");
        }
        throw new IllegalArgumentException("The uploaded file content does not match its file extension.");
    }

    @Override
    public Resource loadFileAsResource(String fileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                throw new SecurityException("Cannot access files outside the storage directory.");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new RuntimeException("File not found or unreadable: " + fileName);
            }
        } catch (MalformedURLException ex) {
            throw new RuntimeException("Malformed URL for file: " + fileName, ex);
        }
    }

    @Override
    public boolean deleteFile(String fileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                return false;
            }
            return Files.deleteIfExists(filePath);
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String storeFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String originalFileName = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "unnamed"));
        if (originalFileName.contains("..") || originalFileName.contains("/") || originalFileName.contains("\\")) {
            throw new IllegalArgumentException("Filename contains invalid path sequence.");
        }
        validateSupportedFile(file, originalFileName);
        String safeBaseName = originalFileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String storedFileName = UUID.randomUUID().toString() + "_" + safeBaseName;

        try {
            Path targetLocation = this.fileStorageLocation.resolve(storedFileName).normalize();
            if (!targetLocation.startsWith(this.fileStorageLocation)) {
                throw new SecurityException("Invalid storage path.");
            }
            try (InputStream upload = file.getInputStream()) {
                Files.copy(upload, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            }
            return storedFileName;
        } catch (IOException ex) {
            throw new RuntimeException("Could not store file " + storedFileName, ex);
        }
    }
}

