package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/** Existing accounts review the invitation; new recipients first create and verify an account. */
public final class StoreInvitationTemplate implements EmailTemplate<StoreInvitationTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;
    private final String siteUrl;
    private final boolean signup;

    public StoreInvitationTemplate(EmailLayout layout, String siteUrl, boolean signup) throws IOException {
        this.layout = layout;
        this.body = EmailLayout.load("store-invitation");
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.signup = signup;
    }

    @Override
    public EmailMessage render(Arguments arguments) {
        String role = switch (arguments.role()) {
            case "MANAGER", "EDITOR" -> "gestionnaire"; // Accept messages queued before the role migration.
            default -> throw new IllegalArgumentException("Invalid invitation role");
        };
        String url = signup ? siteUrl + "/auth?mode=register" : siteUrl + "/stores/invitations?invitation=" + arguments.invitationId();
        String instructions = signup
                ? "Créez un compte avec l’adresse " + arguments.email() + ", confirmez votre adresse e-mail, puis connectez-vous pour accepter ou refuser cette invitation."
                : "Connectez-vous avec l’adresse " + arguments.email() + " pour consulter cette invitation et l’accepter ou la refuser.";
        String action = signup ? "Créer mon compte" : "Consulter l’invitation";
        String subject = signup ? "Vous êtes invité à rejoindre une boutique — créez votre compte" : "Vous êtes invité à rejoindre une boutique";
        String content = EmailLayout.interpolate(body, Map.of("inviterName", EmailLayout.escape(arguments.inviterName()),
                "storeName", EmailLayout.escape(arguments.storeName()), "role", EmailLayout.escape(role),
                "instructions", EmailLayout.escape(instructions), "action", EmailLayout.escape(action), "url", EmailLayout.escape(url)));
        String text = arguments.inviterName() + " vous invite à rejoindre " + arguments.storeName() + " en tant que " + role
                + ".\n\n" + instructions + "\n\n" + action + " : " + url
                + "\n\nAucun accès à la boutique ne sera accordé avant votre acceptation. Si vous ne souhaitez pas rejoindre cette boutique, vous pouvez refuser l’invitation.\n";
        return layout.message(subject, instructions, "INVITATION À UNE BOUTIQUE", "Vous êtes invité à rejoindre une boutique", content, text);
    }

    public record Arguments(UUID invitationId, String storeName, String inviterName, String role, String email) {}
}
