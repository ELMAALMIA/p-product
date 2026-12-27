package com.eTrust.product.service;



public interface EmailService {
    void sendNotification(String to, String subject, String body);
    /** @param sheetUrl link to the product sheet, or null when it could not be created */
    void sendProductCreatedNotification(String to, String productName, String code, String sheetUrl);

    /** @param certificateUrl link to the deletion certificate, or null when it could not be created */
    void sendProductDeletedNotification(String to, Long productId, String certificateUrl);
}