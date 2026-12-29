package com.mycompany.codeextractionocr;

import java.util.ArrayList;
import java.util.List;

public final class SyntaxValidator {

    private SyntaxValidator() {
    }

    public static ValidationResult validate(String code) {
        List<String> issues = new ArrayList<>();
        if (code == null || code.isBlank()) {
            issues.add("No code was extracted.");
            return new ValidationResult(false, issues);
        }

        checkPair(code, '(', ')', "parentheses", issues);
        checkPair(code, '[', ']', "square brackets", issues);
        checkPair(code, '{', '}', "curly brackets", issues);
        checkQuotes(code, '"', "double quotes", issues);
        checkQuotes(code, '\'', "single quotes", issues);

        if (code.indexOf('\ufffd') >= 0 || code.contains("ï¿½")) {
            issues.add("Replacement characters indicate unreadable OCR symbols.");
        }

        long suspiciousLines = code.lines()
                .filter(line -> line.matches(".*[�]{1,}.*"))
                .count();
        if (suspiciousLines > 0) {
            issues.add(suspiciousLines + " line(s) contain suspicious symbols.");
        }

        return new ValidationResult(issues.isEmpty(), List.copyOf(issues));
    }

    private static void checkPair(
            String code,
            char opening,
            char closing,
            String label,
            List<String> issues) {

        int balance = 0;
        for (int index = 0; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == opening) {
                balance++;
            } else if (character == closing) {
                balance--;
                if (balance < 0) {
                    issues.add("Unexpected closing " + label + ".");
                    return;
                }
            }
        }
        if (balance != 0) {
            issues.add("Unbalanced " + label + " (difference: "
                    + balance + ").");
        }
    }

    private static void checkQuotes(
            String code,
            char quote,
            String label,
            List<String> issues) {

        int count = 0;
        boolean escaped = false;
        for (int index = 0; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == quote && !escaped) {
                count++;
            }
            escaped = character == '\\' && !escaped;
            if (character != '\\') {
                escaped = false;
            }
        }
        if (count % 2 != 0) {
            issues.add("Unbalanced " + label + ".");
        }
    }

    public record ValidationResult(boolean valid, List<String> issues) {
    }
}
