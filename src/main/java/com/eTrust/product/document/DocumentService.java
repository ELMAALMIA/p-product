package com.eTrust.product.document;

import com.eTrust.product.entity.ProductEntity;
import com.eTrust.product.exception.ResourceNotFoundException;
import com.eTrust.product.storage.StorageService;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DocumentService {

    private final PdfRenderer renderer;
    private final StorageService storage;
    private final ProductDocumentRepository repository;

    public DocumentService(PdfRenderer renderer, StorageService storage, ProductDocumentRepository repository) {
        this.renderer = renderer;
        this.storage = storage;
        this.repository = repository;
    }

    /** Creates the product sheet, stores it in S3 and records its hash. */
    public DocumentResponse createProductSheet(ProductEntity product, String userName) {
        Map<String, String> rows = productRows(product);
        rows.put("Description", product.getDescription());
        rows.put("Price", String.valueOf(product.getPrice()));
        rows.put("Quantity", String.valueOf(product.getQuantity()));
        rows.put("Stock status", String.valueOf(product.getInventoryStatus()));
        rows.put("Added on", format(product.getCreatedAt()));
        rows.put("Added by", userName);
        byte[] pdf = renderer.render("Product sheet", decodeImage(product.getImage()), rows);
        return archive(product, DocumentType.PRODUCT_SHEET, "product-sheet.pdf", pdf, userName);
    }

    /** Creates the proof of deletion: what was deleted, when and by whom. */
    public DocumentResponse createDeletionCertificate(ProductEntity product, String userName, Instant deletedAt) {
        Map<String, String> rows = productRows(product);
        rows.put("Added on", format(product.getCreatedAt()));
        rows.put("Deleted on", format(deletedAt));
        rows.put("Deleted by", userName);
        rows.put("Product sheet SHA-256", repository
                .findFirstByProductIdAndTypeOrderByIdDesc(product.getId(), DocumentType.PRODUCT_SHEET.name())
                .map(ProductDocumentEntity::getSha256)
                .orElse("No product sheet archived"));
        byte[] pdf = renderer.render("Deletion certificate", null, rows);
        return archive(product, DocumentType.DELETION_CERTIFICATE, "deletion-certificate.pdf", pdf, userName);
    }

    public List<DocumentResponse> findByProduct(Long productId) {
        return repository.findByProductIdOrderById(productId).stream().map(this::toResponse).toList();
    }

    /** Recalculates the hash of the stored file and compares it with the recorded one. */
    public DocumentVerification verify(Long documentId) {
        ProductDocumentEntity document = repository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
        String actual = storage.read(document.getStorageKey()).map(DocumentService::sha256).orElse(null);
        return new DocumentVerification(documentId, document.getSha256().equals(actual), document.getSha256(), actual);
    }

    private DocumentResponse archive(ProductEntity product, DocumentType type, String fileName,
                                     byte[] pdf, String userName) {
        // The reference is unique for ever, unlike the id when the database is recreated
        String key = "products/" + product.getInternalReference() + "/" + fileName;
        storage.store(key, pdf, "application/pdf");
        return toResponse(repository.save(new ProductDocumentEntity(
                product.getId(), type, key, sha256(pdf), pdf.length, userName, Instant.now())));
    }

    private DocumentResponse toResponse(ProductDocumentEntity d) {
        return new DocumentResponse(d.getId(), d.getProductId(), d.getType(), d.getSha256(), d.getSizeBytes(),
                d.getCreatedBy(), d.getCreatedAt(), storage.createDownloadLink(d.getStorageKey()));
    }

    private static Map<String, String> productRows(ProductEntity product) {
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("Reference", product.getInternalReference());
        rows.put("Code", product.getCode());
        rows.put("Name", product.getName());
        rows.put("Category", product.getCategory());
        return rows;
    }

    /** Content of a "data:image/...;base64,..." value, or null for anything else, such as a URL. */
    private static byte[] decodeImage(String image) {
        if (image == null || !image.startsWith("data:image/")) return null;
        int start = image.indexOf(";base64,");
        if (start < 0) return null;
        try {
            return Base64.getDecoder().decode(image.substring(start + ";base64,".length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String format(Instant instant) {
        return instant.truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
