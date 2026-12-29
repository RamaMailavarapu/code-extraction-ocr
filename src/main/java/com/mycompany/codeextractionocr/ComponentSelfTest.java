package com.mycompany.codeextractionocr;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

public final class ComponentSelfTest {

    private ComponentSelfTest() {
    }

    public static void main(String[] args) {
        testFrameDifference();
        testCodeMerging();
        testSyntaxValidation();
        System.out.println("All component self-tests passed.");
    }

    private static void testFrameDifference() {
        BufferedImage first = solidImage(Color.BLACK);
        BufferedImage identical = solidImage(Color.BLACK);
        BufferedImage different = solidImage(Color.WHITE);

        require(
                StableFrameSelector.difference(first, identical) == 0.0,
                "Identical frames must have zero difference"
        );
        require(
                StableFrameSelector.difference(first, different) > 0.95,
                "Clearly different frames must have high difference"
        );
    }

    private static void testCodeMerging() {
        String merged = CodeMerger.merge(List.of(
                "line one\nline two",
                "line one\nline two\nline three",
                "line two\nline three\nline four"
        ));
        String expected = String.join(
                System.lineSeparator(),
                "line one", "line two", "line three", "line four");
        require(
                merged.equals(expected),
                "Overlapping OCR snapshots must merge without duplicates"
        );
    }

    private static void testSyntaxValidation() {
        require(
                SyntaxValidator.validate(
                        "class Example { void run() { call(); } }").valid(),
                "Balanced code must pass validation"
        );
        require(
                !SyntaxValidator.validate(
                        "class Example { void run( {").valid(),
                "Unbalanced code must fail validation"
        );
    }

    private static BufferedImage solidImage(Color colour) {
        BufferedImage image = new BufferedImage(
                320, 180, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(colour);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.dispose();
        return image;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
