package com.eTrust.product.unit.service;

import com.eTrust.product.service.impl.EmailServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock private JavaMailSender mailSender;

    @InjectMocks
    private EmailServiceImpl service;

    @Test
    @DisplayName("sendNotification() : should send when there is a recipient")
    void send_withRecipient() {
        service.sendProductDeletedNotification("user@example.test", 1L);

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("sendNotification() : should skip when there is no recipient")
    void send_withoutRecipient() {
        service.sendProductDeletedNotification(null, 1L);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
