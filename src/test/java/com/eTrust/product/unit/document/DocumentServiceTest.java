package com.eTrust.product.unit.document;

import com.eTrust.product.InMemoryStorage;
import com.eTrust.product.document.DocumentResponse;
import com.eTrust.product.document.DocumentService;
import com.eTrust.product.document.DocumentType;
import com.eTrust.product.document.PdfRenderer;
import com.eTrust.product.document.ProductDocumentEntity;
import com.eTrust.product.document.ProductDocumentRepository;
import com.eTrust.product.entity.ProductEntity;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final String SHEET_KEY = "products/REF-ABC12345/product-sheet.pdf";
    private static final String PNG = "data:image/png;base64,"
            + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

    @Mock private ProductDocumentRepository repository;

    private final InMemoryStorage storage = new InMemoryStorage();
    private DocumentService service;
    private ProductEntity product;

    @BeforeEach
    void setUp() {
        service = new DocumentService(new PdfRenderer(), storage, repository);

        product = new ProductEntity();
        product.setId(1L);
        product.setInternalReference("REF-ABC12345");
        product.setCode("PROD001");
        product.setName("Clé USB été");
        product.setCategory("Electronics");
        product.setImage(PNG);
        product.setPrice(19.99);
        product.setQuantity(10);
        product.setCreatedAt(Instant.parse("2026-12-26T10:00:00Z"));
    }

    @Test
    @DisplayName("createProductSheet() : should store a readable PDF and record its hash")
    void sheet_isStored() throws IOException {
        when(repository.save(any())).then(returnsFirstArg());

        DocumentResponse sheet = service.createProductSheet(product, "ayoub");

        assertThat(sheet.type()).isEqualTo(DocumentType.PRODUCT_SHEET);
        assertThat(sheet.sha256()).matches("[0-9a-f]{64}");
        assertThat(sheet.sizeBytes()).isEqualTo(storage.files.get(SHEET_KEY).length);
        assertThat(sheet.downloadUrl()).endsWith(SHEET_KEY);
        assertThat(textOf(SHEET_KEY)).contains("Product sheet", "REF-ABC12345", "Clé USB été", "19.99", "ayoub");
    }

    @Test
    @DisplayName("createProductSheet() : should accept unusable images, unsupported characters and long texts")
    void sheet_difficultContent() throws IOException {
        when(repository.save(any())).then(returnsFirstArg());
        product.setName("Phone \uD83D\uDCF1\n\tnew");
        product.setDescription("word ".repeat(3000) + "x".repeat(500) + " END");

        for (String image : new String[]{"https://example.com/a.png", "data:image/png;base64,abc",
                "data:image/png;base64,AAAA", "x", null}) {
            product.setImage(image);
            service.createProductSheet(product, "ayoub");
        }

        assertThat(textOf(SHEET_KEY)).contains("Phone ? new", "END");
    }

    @Test
    @DisplayName("createDeletionCertificate() : should say what was deleted, when, by whom, and quote the sheet hash")
    void certificate_isStored() throws IOException {
        when(repository.save(any())).then(returnsFirstArg());
        ProductDocumentEntity sheet = new ProductDocumentEntity(
                1L, DocumentType.PRODUCT_SHEET, SHEET_KEY, "a".repeat(64), 10, "ayoub", Instant.now());
        when(repository.findFirstByProductIdAndTypeOrderByIdDesc(1L, "PRODUCT_SHEET")).thenReturn(Optional.of(sheet));

        DocumentResponse certificate = service.createDeletionCertificate(
                product, "auditor", Instant.parse("2026-12-27T09:30:00Z"));

        assertThat(certificate.type()).isEqualTo(DocumentType.DELETION_CERTIFICATE);
        assertThat(textOf("products/REF-ABC12345/deletion-certificate.pdf"))
                .contains("Deletion certificate", "REF-ABC12345", "2026-12-27T09:30:00Z", "auditor", "a".repeat(64));
    }

    @Test
    @DisplayName("verify() : should detect a modified or missing file")
    void verify_detectsChanges() {
        when(repository.save(any())).then(returnsFirstArg());
        service.createProductSheet(product, "ayoub");
        ArgumentCaptor<ProductDocumentEntity> saved = ArgumentCaptor.forClass(ProductDocumentEntity.class);
        verify(repository).save(saved.capture());
        when(repository.findById(5L)).thenReturn(Optional.of(saved.getValue()));

        assertThat(service.verify(5L).intact()).isTrue();

        storage.files.get(SHEET_KEY)[100] ^= 1;
        assertThat(service.verify(5L).intact()).isFalse();

        storage.files.clear();
        assertThat(service.verify(5L).intact()).isFalse();
        assertThat(service.verify(5L).actualSha256()).isNull();
    }

    private String textOf(String key) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(storage.files.get(key))) {
            return new PDFTextStripper().getText(pdf);
        }
    }
}
