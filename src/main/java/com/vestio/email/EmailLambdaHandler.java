package com.vestio.email;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import java.util.Map;

/** Direct asynchronous Lambda invocation, with errors propagated for AWS retry/DLQ handling. */
public final class EmailLambdaHandler implements RequestHandler<Map<String, String>, Void> {
    @Override
    public Void handleRequest(Map<String, String> event, Context context) {
        try {
            Application.DELIVERY.send(event);
            return null;
        } catch (Exception failure) {
            throw new IllegalStateException("Email delivery failed");
        }
    }

    private static final class Application {
        private static final EmailDelivery DELIVERY = EmailApplication.create();
    }
}
