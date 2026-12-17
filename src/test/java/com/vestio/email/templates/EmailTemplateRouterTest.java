package com.vestio.email.templates;

import com.vestio.email.EmailDelivery;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmailTemplateRouterTest {
    @Test
    void routesEachTypeAndPopulatesOnlyItsOwnArguments() throws Exception {
        var router = new EmailTemplateRouter("https://vestyy.com/");
        var welcome = router.render("welcome", Map.of("firstName", "Jane <&>")).orElseThrow();
        assertTrue(welcome.subject().startsWith("Bienvenue"));
        assertTrue(welcome.html().contains("Jane &lt;&amp;&gt;"));
        assertTrue(welcome.text().contains("Jane <&>"));
        assertTrue(router.render("welcome", Map.of()).orElseThrow().text().contains("Bonjour vous"));

        var pin = Map.of("pin", "012345", "expiresAt", Instant.now().plusSeconds(600).toString());
        var verification = router.render("verification", pin).orElseThrow();
        assertTrue(verification.subject().contains("Confirmez"));
        assertTrue(verification.html().contains("012345"));
        assertTrue(verification.text().contains("012345"));
        var reset = router.render("password-reset", pin).orElseThrow();
        assertTrue(reset.subject().contains("Réinitialisez"));
        assertTrue(reset.html().contains("012345"));

        // A password-changed message requires no PIN or other template's fields.
        var changed = router.render("password-changed", Map.of()).orElseThrow();
        assertTrue(changed.subject().contains("a été modifié"));
        assertTrue(changed.html().contains("https://vestyy.com/login"));

        var listingId = UUID.randomUUID();
        var published = router.render("listing-published", Map.of("listingId", listingId.toString(),
                "listingTitle", "Chemise <&> {{content}} $1")).orElseThrow();
        assertTrue(published.subject().contains("annonce est en ligne"));
        assertTrue(published.html().contains("Chemise &lt;&amp;&gt; {{content}} $1"));
        assertTrue(published.html().contains("https://vestyy.com/listings/" + listingId));
        assertTrue(published.text().contains("Chemise <&> {{content}} $1"));

        for (var message : new EmailMessage[]{welcome, verification, reset, changed, published}) {
            assertFalse(message.subject().toLowerCase(java.util.Locale.ROOT).contains("vestio"));
            assertFalse(message.subject().toLowerCase(java.util.Locale.ROOT).contains("vestyy"));
            assertTrue(message.html().contains("<title>" + EmailLayout.escape(message.subject()) + "</title>"));
            assertTrue(message.html().contains("src=\"https://static.vestyy.com/static/logo.png\""));
            assertFalse(message.html().contains("vestio<span"));
        }
    }

    @Test
    void storeInvitationsUseDifferentAccountAndSignupActionsAndEscapeNames() throws Exception {
        var router = new EmailTemplateRouter("https://vestyy.com/");
        var id = UUID.randomUUID();
        var fields = Map.of("invitationId", id.toString(), "storeName", "Sage <&>", "inviterName", "Nora <&>", "role", "EDITOR", "recipient", "invitee@example.com");
        var existing = router.render("store-invitation", fields).orElseThrow();
        var signup = router.render("store-invitation-signup", fields).orElseThrow();
        assertTrue(existing.html().contains("/stores/invitations?invitation=" + id));
        assertFalse(existing.html().contains("mode=register"));
        assertTrue(signup.html().contains("/auth?mode=register"));
        assertTrue(signup.text().contains("Créez un compte"));
        assertTrue(signup.text().contains("invitee@example.com"));
        assertNotEquals(existing.subject(), signup.subject());
        assertTrue(existing.text().contains("gestionnaire"));
        assertFalse(existing.text().contains("éditeur"));
        assertTrue(existing.html().contains("Sage &lt;&amp;&gt;"));
        assertTrue(existing.html().contains("Nora &lt;&amp;&gt;"));
        assertThrows(IllegalArgumentException.class, () -> router.render("store-invitation", Map.of()));
    }

    @Test
    void rejectsMissingOrMalformedArgumentsForTheSelectedTemplate() throws Exception {
        var router = new EmailTemplateRouter("https://vestyy.com");
        for (var type : new String[]{"verification", "password-reset", "listing-published"}) {
            assertThrows(IllegalArgumentException.class, () -> router.render(type, Map.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> router.render("unknown", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> router.render("listing-published",
                Map.of("listingId", "invalid", "listingTitle", "Shirt")));
        assertThrows(IllegalArgumentException.class, () -> router.render("listing-published",
                Map.of("listingId", UUID.randomUUID().toString(), "listingTitle", " ")));
        for (var type : new String[]{"verification", "password-reset"}) {
            assertThrows(IllegalArgumentException.class, () -> router.render(type,
                    Map.of("pin", "12345", "expiresAt", Instant.now().plusSeconds(600).toString())));
            assertThrows(java.time.format.DateTimeParseException.class, () -> router.render(type,
                    Map.of("pin", "012345", "expiresAt", "invalid")));
            assertTrue(router.render(type, Map.of("pin", "012345", "expiresAt", Instant.now().minusSeconds(1).toString())).isEmpty());
        }
    }

    @Test
    void malformedRequestCannotReachTheProvider() throws Exception {
        var resend = org.mockito.Mockito.mock(com.resend.Resend.class);
        var delivery = new EmailDelivery(resend, new EmailTemplateRouter("https://vestyy.com"), "Vestio <hi@vestyy.com>");
        var event = new HashMap<>(Map.of("type", "listing-published", "deliveryId", UUID.randomUUID().toString(),
                "recipient", "seller@example.com", "listingTitle", "Shirt"));
        assertThrows(IllegalArgumentException.class, () -> delivery.send(event));
        org.mockito.Mockito.verifyNoInteractions(resend);
    }
}
