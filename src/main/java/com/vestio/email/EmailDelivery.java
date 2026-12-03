package com.vestio.email;

import com.vestio.email.templates.EmailTemplateRouter;

import com.resend.Resend;
import com.resend.core.net.RequestOptions;
import com.resend.services.emails.model.CreateEmailOptions;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/** Only IAM-authorized callers can request these predefined transactional messages. */
public final class EmailDelivery {
    private final Resend resend;
    private final EmailTemplateRouter templates;
    private final String from;

    public EmailDelivery(Resend resend, EmailTemplateRouter templates, String from) {
        this.resend = resend;
        this.templates = templates;
        this.from = from;
    }

    public void send(Map<String, String> event) {
        String type = required(event, "type");
        String id = UUID.fromString(required(event, "deliveryId")).toString();
        String recipient = required(event, "recipient");
        if (recipient.contains("\r") || recipient.contains("\n") || !recipient.contains("@")) {
            throw new IllegalArgumentException("Invalid email recipient");
        }
        var rendered = templates.render(type, event);
        if (rendered.isEmpty()) return;
        var message = rendered.get();
        try {
            resend.emails().send(CreateEmailOptions.builder().from(from).to(recipient)
                    .subject(message.subject()).html(message.html()).text(message.text()).build(),
                    RequestOptions.builder().setIdempotencyKey(type + "/" + id).timeout(Duration.ofSeconds(5)).build());
        } catch (Exception failure) {
            // Provider exceptions can contain addresses, credentials or PINs. Do not retain their cause.
            throw new IllegalStateException("Email provider delivery failed");
        }
    }

    private static String required(Map<String, String> event, String key) {
        String value = event.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing email field: " + key);
        return value;
    }
}
