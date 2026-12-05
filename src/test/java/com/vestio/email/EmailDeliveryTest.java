package com.vestio.email;

import com.vestio.email.templates.WelcomeTemplate;
import com.vestio.email.templates.VerificationTemplate;
import com.vestio.email.templates.PasswordResetTemplate;
import com.vestio.email.templates.PasswordChangedTemplate;
import com.vestio.email.templates.ListingPublishedTemplate;
import com.vestio.email.templates.EmailLayout;
import com.vestio.email.templates.EmailTemplateRouter;

import com.resend.Resend;
import com.resend.services.emails.Emails;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.core.net.RequestOptions;
import com.resend.core.exception.ResendException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailDeliveryTest {
    @Test
    void everyTemplateHasSharedLayoutTextAndEscapedDynamicValues() throws Exception {
        var layout = new EmailLayout();
        var messages = List.of(new WelcomeTemplate(layout, "https://vestyy.com/?a=1&b=2")
                        .render(new WelcomeTemplate.Arguments("<script>{{siteUrl}} $1</script>")),
                new VerificationTemplate(layout).render(new VerificationTemplate.Arguments("012345", Instant.now().plusSeconds(600))),
                new PasswordResetTemplate(layout).render(new PasswordResetTemplate.Arguments("012345", Instant.now().plusSeconds(600))),
                new PasswordChangedTemplate(layout, "https://vestyy.com/").render(new PasswordChangedTemplate.Arguments()),
                new ListingPublishedTemplate(layout, "https://vestyy.com")
                        .render(new ListingPublishedTemplate.Arguments(UUID.randomUUID(), "<img> $1 {{content}}")));
        for (var message : messages) {
            assertTrue(message.html().startsWith("<!doctype html>"));
            assertTrue(message.html().contains("https://static.vestyy.com/static/logo.png"));
            assertFalse(message.html().contains("{{heading}}"));
            assertFalse(message.text().isBlank());
        }
        assertTrue(messages.getFirst().html().contains("&lt;script&gt;{{siteUrl}} $1&lt;/script&gt;"));
        assertTrue(messages.getFirst().html().contains("?a=1&amp;b=2"));
        assertTrue(messages.get(4).html().contains("&lt;img&gt; $1 {{content}}"));
        assertTrue(messages.get(3).text().contains("https://vestyy.com/login"));
    }

    @Test
    void sendsEverySupportedEventWithStableIdempotencyKey() throws Exception {
        var resend = mock(Resend.class);
        var emails = mock(Emails.class);
        when(resend.emails()).thenReturn(emails);
        var delivery = new EmailDelivery(resend, new EmailTemplateRouter("https://vestyy.com"), "Vestio <hi@vestyy.com>");
        for (String type : List.of("welcome", "verification", "password-reset", "password-changed", "listing-published")) {
            var event = event(type);
            delivery.send(event);
            var email = ArgumentCaptor.forClass(CreateEmailOptions.class);
            var options = ArgumentCaptor.forClass(RequestOptions.class);
            verify(emails).send(email.capture(), options.capture());
            assertEquals(type + "/" + event.get("deliveryId"), options.getValue().getIdempotencyKey());
            assertEquals(List.of("jane@example.com"), email.getValue().getTo());
            assertFalse(email.getValue().getHtml().isBlank());
            assertFalse(email.getValue().getText().isBlank());
            clearInvocations(emails);
        }
    }

    @Test
    void skipsExpiredPinsAndRejectsUnsupportedOrMalformedEvents() throws Exception {
        var resend = mock(Resend.class);
        var delivery = new EmailDelivery(resend, new EmailTemplateRouter("https://vestyy.com"), "Vestio <hi@vestyy.com>");
        var expired = event("verification");
        expired.put("expiresAt", Instant.now().minusSeconds(1).toString());
        delivery.send(expired);
        assertThrows(IllegalArgumentException.class, () -> delivery.send(event("arbitrary-html")));
        var invalid = event("verification");
        invalid.put("pin", "<script>");
        assertThrows(IllegalArgumentException.class, () -> delivery.send(invalid));
        verifyNoInteractions(resend);
    }

    @Test
    void propagatesProviderFailureForRetryWithoutSensitiveDetails() throws Exception {
        var resend = mock(Resend.class);
        var emails = mock(Emails.class);
        when(resend.emails()).thenReturn(emails);
        when(emails.send(any(CreateEmailOptions.class), any(RequestOptions.class))).thenThrow(new ResendException(503, "secret-pin-address"));
        var delivery = new EmailDelivery(resend, new EmailTemplateRouter("https://vestyy.com"), "Vestio <hi@vestyy.com>");
        var failure = assertThrows(IllegalStateException.class, () -> delivery.send(event("welcome")));
        assertNull(failure.getCause());
        assertFalse(failure.getMessage().contains("secret-pin-address"));
    }

    private static Map<String, String> event(String type) {
        return new HashMap<>(Map.of("type", type, "deliveryId", UUID.randomUUID().toString(),
                "recipient", "jane@example.com", "firstName", "Jane", "pin", "012345",
                "expiresAt", Instant.now().plusSeconds(600).toString(), "listingId", UUID.randomUUID().toString(), "listingTitle", "Shirt"));
    }
}
