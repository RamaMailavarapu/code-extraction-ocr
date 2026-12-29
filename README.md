# Source Code Extraction from Programming Videos

A Java 17 desktop application that reads source code from programming images and video tutorials, and turns it into text you can edit.

This was my MSc Computer Science major project at Nottingham Trent University (2026).

## How it works

1. **Frame extraction:** takes frames from the video with JavaCV/FFmpeg.
2. **Code region:** crops each frame to the area that shows code.
3. **Frame selection:** keeps the sharpest frame in each group and removes duplicates.
4. **Preprocessing:** prepares the image for OCR.
5. **OCR:** reads the text with Tesseract (Tess4J).
6. **Post-processing:** fixes common OCR mistakes in code.
7. **Merging:** joins the text from many frames into one source file, then runs simple syntax checks.

## Result

I measured accuracy against ground truth that I prepared by hand. The strongest controlled test reached **81.5% average character accuracy**.

## Built with

Java 17, Swing, Tess4J (Tesseract OCR), JavaCV/FFmpeg, OpenCV, Maven.

## Run it

1. Install [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) with the English language data.
2. Build and start:

```bash
mvn clean compile
mvn exec:java
```

3. In the app, choose an image or video, an output folder and your `tessdata` folder, then press **Start Extraction**.

The evaluator classes use my own test folders (`C:\ocr-test`). Change the paths at the top of each class to use them.

## Known limits

- Accuracy depends on video quality, font and colours.
- The syntax checks are simple and do not replace a compiler.
