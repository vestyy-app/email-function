package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;
import java.time.Instant;

public final class VerificationTemplate implements EmailTemplate<VerificationTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;

    public VerificationTemplate(EmailLayout layout) throws IOException {
        this.layout = layout;
        body = EmailLayout.load("verification");
    }

    @Override
    public EmailMessage render(Arguments arguments) {
        String pin = arguments.pin();
        String content = EmailLayout.interpolate(body, Map.of("pin", EmailLayout.escape(pin)));
        String text = "Votre code de confirmation Vestio : " + pin
                + "\nIl expire dans 10 minutes. Seul le dernier code envoyé est valide."
                + "\nSi vous n’avez pas demandé ce code, vous pouvez ignorer cet e-mail.\n\nL’équipe Vestio\n";
        return layout.message("Vestio — confirmez votre adresse e-mail",
                "Votre code de confirmation expire dans 10 minutes.",
                "CONFIRMATION DE VOTRE COMPTE", "Confirmez votre adresse e-mail", content, text);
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
