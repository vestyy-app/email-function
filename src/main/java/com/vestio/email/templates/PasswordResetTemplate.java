package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;
import java.time.Instant;

public final class PasswordResetTemplate implements EmailTemplate<PasswordResetTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;

    public PasswordResetTemplate(EmailLayout layout) throws IOException {
        this.layout = layout;
        body = EmailLayout.load("password-reset");
    }

    @Override
    public EmailMessage render(Arguments arguments) {
        String pin = arguments.pin();
        String content = EmailLayout.interpolate(body, Map.of("pin", EmailLayout.escape(pin)));
        String text = "Votre code de réinitialisation Vestyy : " + pin
                + "\nIl expire dans 10 minutes. Seul le dernier code envoyé est valide."
                + "\nSi vous n’avez pas demandé ce code, ignorez cet e-mail. Votre mot de passe reste inchangé.\n";
        return layout.message("Vestyy — réinitialisez votre mot de passe", "Votre code de réinitialisation expire dans 10 minutes.",
                "SÉCURITÉ DE VOTRE COMPTE", "Réinitialisez votre mot de passe", content, text);
    }

    @Override
    public boolean isExpired(Arguments arguments) {
        return !arguments.expiresAt().isAfter(Instant.now());
    }

    public record Arguments(String pin, Instant expiresAt) {
        public Arguments {
            if (pin == null || !pin.matches("[0-9]{6}")) throw new IllegalArgumentException("Invalid PIN format");
            if (expiresAt == null) throw new IllegalArgumentException("Missing PIN expiry");
        }
    }
}
