package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;

public final class WelcomeTemplate implements EmailTemplate<WelcomeTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;
    private final String siteUrl;

    public WelcomeTemplate(EmailLayout layout, String siteUrl) throws IOException {
        this.layout = layout;
        body = EmailLayout.load("welcome");
        this.siteUrl = siteUrl;
    }

    @Override
    public EmailMessage render(Arguments arguments) {
        String firstName = arguments.firstName();
        String name = firstName == null || firstName.isBlank() ? "vous" : firstName.strip();
        String content = EmailLayout.interpolate(body, Map.of("firstName", EmailLayout.escape(name), "siteUrl", EmailLayout.escape(siteUrl)));
        String text = "Bonjour " + name + ",\n\n"
                + "Bienvenue chez Vestio. Une nouvelle histoire pour votre dressing.\n\n"
                + "Découvrez des pièces qui vous ressemblent, donnez une seconde vie aux vôtres "
                + "et échangez directement avec la communauté au Maroc.\n\n"
                + "Explorez Vestio : " + siteUrl + "\n\n"
                + "Votre adresse e-mail est confirmée. Vous pouvez vous connecter et profiter de Vestio.\n\n"
                + "À très vite,\nL’équipe Vestio\n";
        return layout.message("Bienvenue chez Vestio — votre dressing a de l’avenir",
                "Votre compte est prêt. Une nouvelle histoire commence pour votre dressing.",
                "BIENVENUE DANS LA COMMUNAUTÉ", "Votre dressing. Une nouvelle histoire.", content, text);
    }

    public record Arguments(String firstName) { }
}
