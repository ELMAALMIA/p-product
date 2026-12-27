package com.eTrust.product.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Details of a file kept in S3. Not linked to products by a foreign key: it must outlive them. */
@Entity
@Table(name = "product_documents")
public class ProductDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long productId;

    // Plain text: an enum column gets a CHECK constraint that ddl-auto=update never extends
    @Column(nullable = false, updatable = false, length = 40)
    private String type;

    @Column(nullable = false, updatable = false, unique = true)
    private String storageKey;

    @Column(nullable = false, updatable = false, length = 64)
    private String sha256;

    @Column(nullable = false, updatable = false)
    private long sizeBytes;

    @Column(nullable = false, updatable = false)
    private String createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ProductDocumentEntity() {}

    public ProductDocumentEntity(Long productId, DocumentType type, String storageKey,
                                 String sha256, long sizeBytes, String createdBy, Instant createdAt) {
        this.productId = productId;
        this.type = type.name();
        this.storageKey = storageKey;
        this.sha256 = sha256;
        this.sizeBytes = sizeBytes;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public DocumentType getType() { return DocumentType.valueOf(type); }
    public String getStorageKey() { return storageKey; }
    public String getSha256() { return sha256; }
    public long getSizeBytes() { return sizeBytes; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
