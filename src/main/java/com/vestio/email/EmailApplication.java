package com.vestio.email;

import com.vestio.email.templates.EmailTemplateRouter;

import com.resend.Resend;
import java.time.Duration;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;

public final class EmailApplication {
    private EmailApplication() { }

    static EmailDelivery create() {
        try (var secrets = SecretsManagerClient.create()) {
            String secretArn = System.getenv("RESEND_API_KEY_SECRET_ARN");
            String key = secrets.getSecretValue(request -> request.secretId(secretArn)).secretString();
            return new EmailDelivery(Resend.builder().apiKey(key).connectTimeout(Duration.ofSeconds(3))
                    .readTimeout(Duration.ofSeconds(5)).build(),
                    new EmailTemplateRouter(System.getenv().getOrDefault("EMAIL_SITE_URL", "https://vestyy.com")),
                    System.getenv().getOrDefault("EMAIL_FROM", "Vestio <onboarding@vestyy.com>"));
        } catch (Exception failure) {
            throw new IllegalStateException("Email service configuration failed");
        }
    }

    public static void main(String[] args) {
        throw new UnsupportedOperationException("Use EmailLambdaHandler with a direct Lambda invocation");
    }
}
