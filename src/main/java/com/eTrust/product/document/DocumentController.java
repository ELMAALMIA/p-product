package com.eTrust.product.document;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Documents", description = "Documents archived for a product")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @Operation(summary = "List a product's documents with temporary download links, even after its deletion")
    @GetMapping("/products/{productId}/documents")
    public List<DocumentResponse> findByProduct(@PathVariable Long productId) {
        return documentService.findByProduct(productId);
    }

    @Operation(summary = "Check that a stored document has not been modified")
    @GetMapping("/documents/{id}/verify")
    public DocumentVerification verify(@PathVariable Long id) {
        return documentService.verify(id);
    }
}
