package com.subhash.ims.service.receipt;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Phones often store a portrait photo lying on its side, with an EXIF tag saying how to turn it.
 * {@link javax.imageio.ImageIO} ignores that tag, and OCR cannot read sideways text.
 */
final class PhotoOrientation {

    private PhotoOrientation() {}

    private static final int ORIENTATION_TAG = 0x0112;

    static BufferedImage upright(BufferedImage image, byte[] file) {
        int w = image.getWidth(), h = image.getHeight();
        // Only plain rotations: cameras do not mirror receipts.
        int quarterTurns = switch (orientation(file)) {
            case 3 -> 2;
            case 6 -> 1;
            case 8 -> 3;
            default -> 0;
        };
        if (quarterTurns == 0) return image;

        boolean sideways = quarterTurns != 2;
        BufferedImage out = new BufferedImage(sideways ? h : w, sideways ? w : h, BufferedImage.TYPE_BYTE_GRAY);
        AffineTransform turn = new AffineTransform();
        turn.translate(out.getWidth() / 2.0, out.getHeight() / 2.0);
        turn.quadrantRotate(quarterTurns);                     // clockwise on screen
        turn.translate(-w / 2.0, -h / 2.0);
        Graphics2D g = out.createGraphics();
        g.drawImage(image, turn, null);
        g.dispose();
        return out;
    }

    /** The EXIF orientation of a JPEG (1 to 8); 1, meaning "as stored", when there is none or it is damaged. */
    static int orientation(byte[] file) {
        try {
            ByteBuffer jpeg = ByteBuffer.wrap(file);
            if (jpeg.getShort() != (short) 0xFFD8) return 1;
            // Walk the header segments until the EXIF one (APP1) or the image data.
            while (jpeg.remaining() >= 4) {
                int marker = jpeg.getShort() & 0xFFFF;
                int length = jpeg.getShort() & 0xFFFF;
                int next = jpeg.position() + length - 2;
                if (marker == 0xFFDA) break;
                if (marker == 0xFFE1 && length > 14 && jpeg.getInt() == 0x45786966 /* "Exif" */) {
                    jpeg.getShort();
                    return fromTiff(jpeg.slice());
                }
                jpeg.position(next);
            }
        } catch (RuntimeException e) {
            return 1;
        }
        return 1;
    }

    private static int fromTiff(ByteBuffer tiff) {
        tiff.order(tiff.getShort(0) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff.getInt(4);
        int entries = tiff.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * 12;
            if ((tiff.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) return tiff.getShort(entry + 8);
        }
        return 1;
    }
}
