package com.eTrust.product.unit.service;

import com.eTrust.product.service.impl.EmailServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock private JavaMailSender mailSender;

    @InjectMocks
    private EmailServiceImpl service;

    @Test
    @DisplayName("sendNotification() : should send when there is a recipient")
    void send_withRecipient() {
        service.sendNotification("user@example.test", "subject", "body");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("sendNotification() : should skip when there is no recipient")
    void send_withoutRecipient() {
        service.sendNotification(null, "subject", "body");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("sendProductCreatedNotification() : should include the sheet link only when there is one")
    void created_withAndWithoutLink() {
        service.sendProductCreatedNotification("user@example.test", "Phone", "PROD001", "http://link.test/a.pdf");
        service.sendProductCreatedNotification("user@example.test", "Phone", "PROD001", null);

        ArgumentCaptor<SimpleMailMessage> mails = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(2)).send(mails.capture());
        assertThat(mails.getAllValues().get(0).getText()).contains("PROD001", "http://link.test/a.pdf");
        assertThat(mails.getAllValues().get(1).getText()).contains("PROD001").doesNotContain("link");
    }
}
