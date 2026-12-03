package com.vestio.email.templates;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

public final class ListingPublishedTemplate implements EmailTemplate<ListingPublishedTemplate.Arguments> {
    private final EmailLayout layout;
    private final String body;
    private final String siteUrl;

    public ListingPublishedTemplate(EmailLayout layout, String siteUrl) throws IOException {
        this.layout = layout;
        body = EmailLayout.load("listing-published");
        this.siteUrl = siteUrl;
    }

    @Override
    public EmailMessage render(Arguments arguments) {
        String title = arguments.listingTitle();
        UUID listingId = arguments.listingId();
        String url = siteUrl.replaceAll("/+$", "") + "/listings/" + listingId;
        String content = EmailLayout.interpolate(body, Map.of("listingTitle", EmailLayout.escape(title), "listingUrl", EmailLayout.escape(url)));
        return layout.message("Vestyy — votre annonce est en ligne", "Votre annonce est prête à être découverte.",
                "VOTRE ANNONCE EST PUBLIÉE", "Votre pièce commence une nouvelle histoire", content,
                "Votre annonce « " + title + " » est maintenant publiée sur Vestyy.\nConsultez votre annonce : " + url + "\n");
    }

    public record Arguments(UUID listingId, String listingTitle) {
        public Arguments {
            if (listingId == null) throw new IllegalArgumentException("Missing listing ID");
            if (listingTitle == null || listingTitle.isBlank()) throw new IllegalArgumentException("Missing listing title");
        }
    }
}
