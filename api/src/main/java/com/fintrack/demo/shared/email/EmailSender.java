package com.fintrack.demo.shared.email;

public interface EmailSender {
    void send(String to, String subject, String text, String html);
}
