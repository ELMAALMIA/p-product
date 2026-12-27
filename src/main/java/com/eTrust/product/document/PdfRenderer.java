package com.eTrust.product.document;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Draws a simple PDF: a title, an optional image, then label/value rows. */
@Component
public class PdfRenderer {

    private static final Logger log = LoggerFactory.getLogger(PdfRenderer.class);

    // Shipped inside the PDFBox jar; covers Latin, Greek and Cyrillic
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";
    private static final float MARGIN = 50;
    private static final float LABEL_WIDTH = 130;
    private static final float TEXT_SIZE = 10; // keeps a SHA-256 hash on one line
    private static final float LINE_HEIGHT = 16;
    private static final float IMAGE_MAX_SIDE = 180;
    private static final int IMAGE_MAX_PIXELS = 4000;

    public byte[] render(String title, byte[] image, Map<String, String> rows) {
        try (PDDocument document = new PDDocument();
             InputStream fontFile = PDDocument.class.getResourceAsStream(FONT);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.getDocumentInformation().setTitle(title);
            try (Cursor cursor = new Cursor(document, PDType0Font.load(document, fontFile))) {
                cursor.text(title, MARGIN, 20);
                cursor.moveDown(36);
                drawImage(document, cursor, image);
                for (Map.Entry<String, String> row : rows.entrySet()) {
                    drawRow(cursor, row.getKey(), row.getValue());
                }
            }
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create PDF", e);
        }
    }

    private void drawRow(Cursor cursor, String label, String value) throws IOException {
        float width = PDRectangle.A4.getWidth() - 2 * MARGIN - LABEL_WIDTH;
        boolean first = true;
        for (String line : wrap(cursor.font, printable(cursor.font, value), width)) {
            cursor.ensureSpace(LINE_HEIGHT);
            if (first) cursor.text(label, MARGIN, TEXT_SIZE);
            cursor.text(line, MARGIN + LABEL_WIDTH, TEXT_SIZE);
            cursor.moveDown(LINE_HEIGHT);
            first = false;
        }
        cursor.moveDown(4);
    }

    private void drawImage(PDDocument document, Cursor cursor, byte[] image) throws IOException {
        if (image == null || !hasReasonableSize(image)) return;
        PDImageXObject picture;
        try {
            picture = PDImageXObject.createFromByteArray(document, image, "image");
        } catch (IOException | IllegalArgumentException e) {
            log.warn("[PDF] Image left out: {}", e.getMessage());
            return;
        }
        float scale = Math.min(1, IMAGE_MAX_SIDE / Math.max(picture.getWidth(), picture.getHeight()));
        float height = picture.getHeight() * scale;
        cursor.moveDown(height);
        cursor.content.drawImage(picture, MARGIN, cursor.y, picture.getWidth() * scale, height);
        cursor.moveDown(30);
    }

    /** Reads only the header, so a tiny file declaring a huge picture cannot fill the memory. */
    private static boolean hasReasonableSize(byte[] image) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(image))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return false;
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                return reader.getWidth(0) <= IMAGE_MAX_PIXELS && reader.getHeight(0) <= IMAGE_MAX_PIXELS;
            } catch (IOException | RuntimeException e) {
                return false;
            } finally {
                reader.dispose();
            }
        }
    }

    /** Replaces characters the font cannot draw, which would otherwise make PDFBox fail. */
    private static String printable(PDFont font, String text) {
        if (text == null || text.isBlank()) return "-";
        StringBuilder result = new StringBuilder();
        text.strip().replaceAll("\\s+", " ").codePoints().forEach(c -> {
            String character = Character.toString(c);
            try {
                font.encode(character);
                result.append(character);
            } catch (IOException | IllegalArgumentException e) {
                result.append('?');
            }
        });
        return result.toString();
    }

    private static List<String> wrap(PDFont font, String text, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        float width = 0;
        for (int c : text.codePoints().toArray()) {
            String character = Character.toString(c);
            float characterWidth = font.getStringWidth(character) / 1000 * TEXT_SIZE;
            if (width + characterWidth > maxWidth) {
                int space = line.lastIndexOf(" ");
                String rest = space > 0 ? line.substring(space + 1) : "";
                lines.add(space > 0 ? line.substring(0, space) : line.toString());
                line = new StringBuilder(rest);
                width = font.getStringWidth(rest) / 1000 * TEXT_SIZE;
            }
            line.append(character);
            width += characterWidth;
        }
        lines.add(line.toString());
        return lines;
    }

    /** Current drawing position; adds a page when the text reaches the bottom. */
    private static final class Cursor implements AutoCloseable {
        private final PDDocument document;
        private final PDFont font;
        private PDPageContentStream content;
        private float y;

        Cursor(PDDocument document, PDFont font) throws IOException {
            this.document = document;
            this.font = font;
            newPage();
        }

        void newPage() throws IOException {
            if (content != null) content.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            content = new PDPageContentStream(document, page);
            y = PDRectangle.A4.getHeight() - MARGIN - 20;
        }

        void ensureSpace(float height) throws IOException {
            if (y - height < MARGIN) newPage();
        }

        void moveDown(float distance) {
            y -= distance;
        }

        void text(String text, float x, float size) throws IOException {
            content.beginText();
            content.setFont(font, size);
            content.newLineAtOffset(x, y);
            content.showText(text);
            content.endText();
        }

        @Override
        public void close() throws IOException {
            content.close();
        }
    }
}
