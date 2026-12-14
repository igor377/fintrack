package com.fintrack.demo.auth.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.fintrack.demo.shared.email.EmailSender;

@Component
public class PasswordResetMailer {

    private final EmailSender emailSender;
    private final SpringTemplateEngine templateEngine;
    private final String resetUrl;

    public PasswordResetMailer(EmailSender emailSender, SpringTemplateEngine templateEngine,
            @Value("${app.mail.reset-url}") String resetUrl) {
        this.emailSender = emailSender;
        this.templateEngine = templateEngine;
        this.resetUrl = resetUrl;
    }

    public void send(String to, String token) {
        String link = resetUrl + "?token=" + token;

        Context context = new Context();
        context.setVariable("link", link);
        String html = templateEngine.process("email/password-reset", context);

        String text = "Para redefinir sua senha, acesse: " + link;
        emailSender.send(to, "Redefinição de senha", text, html);
    }
}
    
