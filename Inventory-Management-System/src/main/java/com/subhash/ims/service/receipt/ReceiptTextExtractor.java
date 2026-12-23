package com.subhash.ims.service.receipt;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;

/** Gets text out of a receipt: reads PDF text directly, and runs OCR on images and scanned PDFs. */
@Component
public class ReceiptTextExtractor {

    private static final int MAX_PDF_PAGES = 3;
    private final String tessdataPath;

    public ReceiptTextExtractor(@Value("${ims.receipts.tessdata-path:tessdata}") String tessdataPath) {
        this.tessdataPath = tessdataPath;
    }

    public String fromPdf(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setEndPage(MAX_PDF_PAGES);
            String text = stripper.getText(doc);
            if (text.strip().length() >= 40) {
                return text;                                  // a digital PDF: no OCR needed
            }
            // A scanned PDF: render the pages and OCR them.
            PDFRenderer renderer = new PDFRenderer(doc);
            StringBuilder sb = new StringBuilder();
            int pages = Math.min(doc.getNumberOfPages(), MAX_PDF_PAGES);
            for (int i = 0; i < pages; i++) {
                sb.append(ocr(renderer.renderImageWithDPI(i, 300, ImageType.GRAY))).append('\n');
            }
            return sb.toString();
        } catch (IOException e) {
            throw new IllegalArgumentException("This PDF could not be read.");
        }
    }

    public String fromImage(byte[] bytes) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                throw new IllegalArgumentException("This image could not be read. Use a JPEG, PNG, GIF or BMP file.");
            }
            return ocr(prepare(PhotoOrientation.upright(img, bytes)));
        } catch (IOException e) {
            throw new IllegalArgumentException("This image could not be read.");
        }
    }

    /** A second reading for crumpled or unevenly lit photos: shadows are removed before OCR. */
    public String fromImageEnhanced(byte[] bytes) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                throw new IllegalArgumentException("This image could not be read. Use a JPEG, PNG, GIF or BMP file.");
            }
            return ocr(removeShadows(resize(PhotoOrientation.upright(img, bytes), 1500)), 6);
        } catch (IOException e) {
            throw new IllegalArgumentException("This image could not be read.");
        }
    }

    /** Black where a pixel is clearly darker than its surroundings, white elsewhere (adaptive threshold). */
    private static BufferedImage removeShadows(BufferedImage img) {
        final int radius = 30;
        final double darker = 0.85;
        int w = img.getWidth(), h = img.getHeight();
        int[] pixels = img.getRaster().getPixels(0, 0, w, h, (int[]) null);
        long[] sum = new long[(w + 1) * (h + 1)];          // integral image, for fast neighbourhood means
        for (int y = 0; y < h; y++) {
            long row = 0;
            for (int x = 0; x < w; x++) {
                row += pixels[y * w + x];
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + row;
            }
        }
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - radius), y1 = Math.min(h, y + radius + 1);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - radius), x1 = Math.min(w, x + radius + 1);
                long area = sum[y1 * (w + 1) + x1] - sum[y0 * (w + 1) + x1]
                        - sum[y1 * (w + 1) + x0] + sum[y0 * (w + 1) + x0];
                double mean = (double) area / ((y1 - y0) * (x1 - x0));
                out[y * w + x] = pixels[y * w + x] < mean * darker ? 0 : 255;
            }
        }
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        result.getRaster().setPixels(0, 0, w, h, out);
        return result;
    }

    /** Greyscale, and enlarged when small, which helps Tesseract noticeably on phone photos. */
    private static BufferedImage prepare(BufferedImage src) {
        return resize(src, Math.max(src.getWidth(), 1500));
    }

    private static BufferedImage resize(BufferedImage src, int width) {
        int w = src.getWidth(), h = src.getHeight();
        double scale = (double) width / w;
        int nw = (int) Math.round(w * scale), nh = (int) Math.round(h * scale);
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    private String ocr(BufferedImage image) {
        return ocr(image, 4);                                  // 4: a single column of text of variable sizes
    }

    private String ocr(BufferedImage image, int pageSegMode) {
        File dir = tessdataDir();
        boolean french = new File(dir, "fra.traineddata").isFile();
        Tesseract t = new Tesseract();                         // not thread-safe: one instance per call
        t.setDatapath(dir.getAbsolutePath());
        t.setLanguage(french ? "fra+eng" : "eng");
        t.setPageSegMode(pageSegMode);
        t.setOcrEngineMode(1);                                 // LSTM
        try {
            return t.doOCR(image);
        } catch (TesseractException | UnsatisfiedLinkError | NoClassDefFoundError e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Text recognition (OCR) could not start on this machine: " + e.getClass().getSimpleName());
        }
    }

    private File tessdataDir() {
        for (String candidate : List.of(tessdataPath, "Inventory-Management-System/" + tessdataPath)) {
            File f = new File(candidate);
            if (new File(f, "eng.traineddata").isFile()) return f;
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "OCR language data not found. Put eng.traineddata (and fra.traineddata) in the folder '"
                        + tessdataPath + "' or set ims.receipts.tessdata-path.");
    }
}
