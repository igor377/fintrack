package com.fintrack.demo.auth.email;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.fintrack.demo.auth.event.PasswordChangedEvent;
import com.fintrack.demo.shared.email.EmailSender;

@Component
public class PasswordChangedMailer {

    private final EmailSender emailSender;
    private final SpringTemplateEngine templateEngine;

    public PasswordChangedMailer(EmailSender emailSender, SpringTemplateEngine templateEngine) {
        this.emailSender = emailSender;
        this.templateEngine = templateEngine;
    }

    @TransactionalEventListener
    public void onPasswordChanged(PasswordChangedEvent event) {
        send(event.email());
    }

    public void send(String to) {
        String html = templateEngine.process("email/password-changed", new Context());

        String text = "Sua senha foi alterada. Se não foi você, entre em contato com o suporte.";
        emailSender.send(to, "Sua senha foi alterada", text, html);
    }
}
