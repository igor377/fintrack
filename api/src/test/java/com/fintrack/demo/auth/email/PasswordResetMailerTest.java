package com.fintrack.demo.auth.email;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.fintrack.demo.shared.email.EmailSender;

/** E-mail de recuperação renderizado com o modelo de verdade. */
class PasswordResetMailerTest {

    @Test
    void putsTheLinkWithTheTokenInBothVersions() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        EmailSender sender = mock(EmailSender.class);

        new PasswordResetMailer(sender, engine, "http://front/reset-password")
                .send("maria@example.com", "abc123");

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq("maria@example.com"), eq("Redefinição de senha"), text.capture(), html.capture());

        String link = "http://front/reset-password?token=abc123";
        assertTrue(text.getValue().contains(link));
        assertTrue(html.getValue().contains("href=\"" + link + "\""));
    }
}
