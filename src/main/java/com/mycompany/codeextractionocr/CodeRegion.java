package com.mycompany.codeextractionocr;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

public record CodeRegion(double x, double y, double width, double height) {

    public CodeRegion {
        if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > 1 || y + height > 1) {
            throw new IllegalArgumentException(
                    "Code region values must describe an area inside the image");
        }
    }

    public static CodeRegion fullFrame() {
        return new CodeRegion(0, 0, 1, 1);
    }

    public Rectangle toRectangle(BufferedImage image) {
        int left = (int) Math.round(x * image.getWidth());
        int top = (int) Math.round(y * image.getHeight());
        int right = (int) Math.round((x + width) * image.getWidth());
        int bottom = (int) Math.round((y + height) * image.getHeight());
        return new Rectangle(
                left,
                top,
                Math.max(1, right - left),
                Math.max(1, bottom - top)
        );
    }
}
