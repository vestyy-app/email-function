package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;

public final class PasswordChangedTemplate implements EmailTemplate<PasswordChangedTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;
    private final String siteUrl;

    public PasswordChangedTemplate(EmailLayout layout, String siteUrl) throws IOException {
        this.layout = layout;
        body = EmailLayout.load("password-changed");
        this.siteUrl = siteUrl;
    }

    @Override
    public EmailMessage render(Arguments arguments) {

        String loginUrl = siteUrl.replaceAll("/+$", "") + "/login";
        String content = EmailLayout.interpolate(body, Map.of("loginUrl", EmailLayout.escape(loginUrl)));
        String text = "Votre mot de passe Vestio a été modifié.\nConnectez-vous avec votre nouveau mot de passe : " + loginUrl
                + "\nSi vous n’êtes pas à l’origine de cette modification, réinitialisez votre mot de passe et contactez-nous.\n";
        return layout.message("Vestio — votre mot de passe a été modifié", "Votre mot de passe Vestio a été modifié.",
                "SÉCURITÉ DE VOTRE COMPTE", "Votre mot de passe a été modifié", content, text);
    }

    public record Arguments() { }
}
