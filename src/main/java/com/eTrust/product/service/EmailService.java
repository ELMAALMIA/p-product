package com.eTrust.product.service;



public interface EmailService {
    void sendNotification(String to, String subject, String body);
    /** @param sheetUrl link to the product sheet, or null when it could not be created */
    void sendProductCreatedNotification(String to, String productName, String code, String sheetUrl);
    void sendProductDeletedNotification(String to, Long productId);
}