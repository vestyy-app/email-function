package com.vestio.email.templates;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Converts the flat Lambda payload into the selected template's typed arguments. */
public final class EmailTemplateRouter {
    private final Map<String, Binding<?>> templates;

    public EmailTemplateRouter(String siteUrl) throws IOException {
        var uri = URI.create(siteUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("EMAIL_SITE_URL must be an absolute HTTPS URL");
        }
        var layout = new EmailLayout();
        templates = Map.of(
                "welcome", new Binding<>(new WelcomeTemplate(layout, siteUrl),
                        fields -> new WelcomeTemplate.Arguments(fields.get("firstName"))),
                "verification", new Binding<>(new VerificationTemplate(layout),
                        fields -> new VerificationTemplate.Arguments(required(fields, "pin"), expiry(fields))),
                "password-reset", new Binding<>(new PasswordResetTemplate(layout),
                        fields -> new PasswordResetTemplate.Arguments(required(fields, "pin"), expiry(fields))),
                "password-changed", new Binding<>(new PasswordChangedTemplate(layout, siteUrl),
                        fields -> new PasswordChangedTemplate.Arguments()),
                "store-invitation", new Binding<>(new StoreInvitationTemplate(layout, siteUrl, false), EmailTemplateRouter::storeInvitation),
                "store-invitation-signup", new Binding<>(new StoreInvitationTemplate(layout, siteUrl, true), EmailTemplateRouter::storeInvitation),
                "listing-published", new Binding<>(new ListingPublishedTemplate(layout, siteUrl),
                        fields -> new ListingPublishedTemplate.Arguments(UUID.fromString(required(fields, "listingId")),
                                required(fields, "listingTitle"))));
    }

    public Optional<EmailMessage> render(String type, Map<String, String> fields) {
        var template = templates.get(type);
        if (template == null) throw new IllegalArgumentException("Unsupported email type");
        return template.render(fields);
    }

    private static StoreInvitationTemplate.Arguments storeInvitation(Map<String, String> fields) {
        return new StoreInvitationTemplate.Arguments(UUID.fromString(required(fields, "invitationId")), required(fields, "storeName"),
                required(fields, "inviterName"), required(fields, "role"), required(fields, "recipient"));
    }

    static String required(Map<String, String> fields, String key) {
        String value = fields.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing email field: " + key);
        return value;
    }

    private static Instant expiry(Map<String, String> fields) {
        return Instant.parse(required(fields, "expiresAt"));
    }

    /** The compiler pairs each template with its exact argument factory; no unchecked casts. */
    private record Binding<A>(EmailTemplate<A> template, Function<Map<String, String>, A> arguments) {
        Optional<EmailMessage> render(Map<String, String> fields) {
            A values = arguments.apply(fields);
            return template.isExpired(values) ? Optional.empty() : Optional.of(template.render(values));
        }
    }
}
