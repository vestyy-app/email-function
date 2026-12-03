package com.vestio.email.templates;

import org.springframework.core.io.ClassPathResource;
import org.springframework.web.util.HtmlUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared layout and one-pass interpolation; template classes supply escaped dynamic values. */
public final class EmailLayout {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-zA-Z][a-zA-Z0-9]*)}}");
    private final String layout;

    public EmailLayout() throws IOException {
        layout = load("layout");
    }

    public EmailMessage message(String subject, String preheader, String eyebrow, String heading, String content, String text) {
        String html = interpolate(layout, Map.of("title", escape(subject), "preheader", escape(preheader),
                "eyebrow", escape(eyebrow), "heading", escape(heading), "content", content));
        return new EmailMessage(subject, html, text);
    }

    static String load(String name) throws IOException {
        return new ClassPathResource("templates/email/" + name + ".html").getContentAsString(StandardCharsets.UTF_8);
    }

    // One pass: values cannot introduce new placeholders, markup, or regex replacements.
    static String interpolate(String template, Map<String, String> values) {
        return PLACEHOLDER.matcher(template).replaceAll(match -> {
            String value = values.get(match.group(1));
            if (value == null) throw new IllegalArgumentException("Missing email template value: " + match.group(1));
            return Matcher.quoteReplacement(value);
        });
    }

    static String escape(String value) {
        return HtmlUtils.htmlEscape(value);
    }
}
