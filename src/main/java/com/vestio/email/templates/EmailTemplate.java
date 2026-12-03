package com.vestio.email.templates;

/** Each implementation owns one template and the argument type required to populate it. */
public interface EmailTemplate<A> {
    EmailMessage render(A arguments);

    default boolean isExpired(A arguments) {
        return false;
    }
}
