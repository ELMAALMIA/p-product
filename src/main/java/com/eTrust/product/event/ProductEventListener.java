package com.eTrust.product.event;

import com.eTrust.product.document.DocumentResponse;
import com.eTrust.product.document.DocumentService;
import com.eTrust.product.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.function.Supplier;

@Component
public class ProductEventListener {

    private static final Logger log = LoggerFactory.getLogger(ProductEventListener.class);

    private final EmailService emailService;
    private final DocumentService documentService;

    public ProductEventListener(EmailService emailService, DocumentService documentService) {
        this.emailService = emailService;
        this.documentService = documentService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductCreated(ProductCreatedEvent event) {
        log.info("[EVENT] Product created — id={} code={}",
                event.getProduct().getId(),
                event.getProduct().getCode());
        String sheetUrl = createDocument(() ->
                documentService.createProductSheet(event.getProduct(), event.getUserName()));
        emailService.sendProductCreatedNotification(
                event.getUserEmail(),
                event.getProduct().getName(),
                event.getProduct().getCode(),
                sheetUrl
        );
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductDeleted(ProductDeletedEvent event) {
        log.info("[EVENT] Product deleted — id={}", event.getProduct().getId());
        String certificateUrl = createDocument(() -> documentService.createDeletionCertificate(
                event.getProduct(), event.getUserName(), Instant.ofEpochMilli(event.getTimestamp())));
        emailService.sendProductDeletedNotification(
                event.getUserEmail(), event.getProduct().getId(), certificateUrl);
    }

    /** Returns the download link, or null on failure: the email must still be sent. */
    private String createDocument(Supplier<DocumentResponse> document) {
        try {
            return document.get().downloadUrl();
        } catch (RuntimeException e) {
            log.error("[DOCUMENT] Could not archive the document", e);
            return null;
        }
    }
}
