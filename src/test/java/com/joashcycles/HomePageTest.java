package com.joashcycles;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Finds broken links in the page: a missing file or a menu item that goes nowhere. */
class HomePageTest {
    private static final Path WEBAPP = Path.of("src/main/webapp");
    private static final Pattern LINK = Pattern.compile("(?:href|src)=\"([^\"]+)\"");

    @Test
    void everyLinkInThePageGoesSomewhere() throws Exception {
        String page = Files.readString(WEBAPP.resolve("index.html"));
        Matcher link = LINK.matcher(page);
        int checked = 0;
        while (link.find()) {
            String target = link.group(1);
            if (target.startsWith("#")) {
                assertTrue(target.length() == 1 || page.contains("id=\"" + target.substring(1) + "\""), "No section for " + target);
                checked++;
            } else if (!target.matches("[a-z]+:.*")) {
                assertTrue(Files.exists(WEBAPP.resolve(target)), "Missing file " + target);
                checked++;
            }
        }
        assertTrue(checked > 5, "Only " + checked + " links found: the pattern no longer fits the page");
    }
}
