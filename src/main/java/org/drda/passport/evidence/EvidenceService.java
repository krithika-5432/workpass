package org.drda.passport.evidence;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.dispute.RecordMessage;
import org.drda.passport.report.Report;
import org.drda.passport.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** Checks, stores and opens evidence. Files are kept outside the public folder. */
@Service
@Transactional
public class EvidenceService {

    public static final int MAX_FILES = 5;
    private static final long MAX_BYTES = 5L * 1024 * 1024;

    /** The allowed kinds of file, recognised by their first bytes and not by their name. */
    private enum Kind {
        PNG("image/png", ".png", new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}),
        JPG("image/jpeg", ".jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PDF("application/pdf", ".pdf", "%PDF-".getBytes(StandardCharsets.US_ASCII));

        private final String contentType;
        private final String extension;
        private final byte[] firstBytes;

        Kind(String contentType, String extension, byte[] firstBytes) {
            this.contentType = contentType;
            this.extension = extension;
            this.firstBytes = firstBytes;
        }

        private boolean matches(byte[] start) {
            for (int i = 0; i < firstBytes.length; i++) {
                if (i >= start.length || start[i] != firstBytes[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    private final EvidenceRepository evidence;
    private final Path folder;

    public EvidenceService(EvidenceRepository evidence, @Value("${app.upload-dir}") Path folder)
            throws IOException {
        this.evidence = evidence;
        this.folder = Files.createDirectories(folder.toAbsolutePath().normalize());
    }

    /** Browsers send one empty file when nothing was chosen. */
    public static List<MultipartFile> chosen(List<MultipartFile> files) {
        return files == null ? List.of() : files.stream().filter(file -> file != null && !file.isEmpty()).toList();
    }

    /** Throws a RuleException that explains the first problem. */
    public void check(List<MultipartFile> files, long alreadyStored) {
        if (files.size() + alreadyStored > MAX_FILES) {
            throw new RuleException("Attach up to " + MAX_FILES + " files.");
        }
        files.forEach(EvidenceService::kindOf);
    }

    public void storeForReport(List<MultipartFile> files, Report report, User uploader) {
        check(files, evidence.countByReportId(report.getId()));
        files.forEach(file -> store(file, report, null, uploader));
    }

    public void storeForMessage(List<MultipartFile> files, RecordMessage message, User uploader) {
        check(files, 0);
        files.forEach(file -> store(file, null, message, uploader));
    }

    @Transactional(readOnly = true)
    public Resource open(EvidenceFile file) {
        Resource resource = new FileSystemResource(folder.resolve(file.getStoredName()));
        if (!resource.exists()) {
            throw new NotFoundException();
        }
        return resource;
    }

    public void remove(EvidenceFile file) {
        evidence.delete(file);
        afterTransaction(TransactionSynchronization.STATUS_COMMITTED, folder.resolve(file.getStoredName()));
    }

    private void store(MultipartFile file, Report report, RecordMessage message, User uploader) {
        Kind kind = kindOf(file);
        // The name on disk is random, so a name typed by a user never becomes a path.
        String storedName = UUID.randomUUID() + kind.extension;
        Path target = folder.resolve(storedName);
        String fingerprint;
        try (DigestInputStream content = new DigestInputStream(file.getInputStream(), sha256())) {
            Files.copy(content, target);
            fingerprint = HexFormat.of().formatHex(content.getMessageDigest().digest());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        afterTransaction(TransactionSynchronization.STATUS_ROLLED_BACK, target);

        EvidenceFile saved = new EvidenceFile();
        saved.setReport(report);
        saved.setMessage(message);
        saved.setOriginalName(cleanName(file));
        saved.setStoredName(storedName);
        saved.setContentType(kind.contentType);
        saved.setSha256(fingerprint);
        saved.setSizeBytes(file.getSize());
        saved.setUploadedBy(uploader);
        evidence.save(saved);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    private static Kind kindOf(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new RuleException(cleanName(file) + " is larger than 5 MB.");
        }
        try (InputStream content = file.getInputStream()) {
            byte[] start = content.readNBytes(8);
            for (Kind kind : Kind.values()) {
                if (kind.matches(start)) {
                    return kind;
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        throw new RuleException(cleanName(file) + " is not a JPG, PNG or PDF file.");
    }

    private static String cleanName(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return "Evidence";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    // Keeps the folder and the database in step when a save fails.
    private static void afterTransaction(int wantedStatus, Path path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == wantedStatus) {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            }
        });
    }
}
