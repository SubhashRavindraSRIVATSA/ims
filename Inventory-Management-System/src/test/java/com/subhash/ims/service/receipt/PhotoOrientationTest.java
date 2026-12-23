package com.subhash.ims.service.receipt;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.*;

class PhotoOrientationTest {

    /** The header of a JPEG whose EXIF block only says how to turn it. */
    private static byte[] jpeg(int orientation) {
        return ByteBuffer.allocate(38)
                .putShort((short) 0xFFD8).putShort((short) 0xFFE1).putShort((short) 34)
                .put("Exif\0\0".getBytes())
                .put("MM".getBytes()).putShort((short) 42).putInt(8)
                .putShort((short) 1)
                .putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0)
                .putInt(0)
                .array();
    }

    @Test
    void turnsAPhotoStoredOnItsSide() {
        BufferedImage stored = new BufferedImage(4, 2, BufferedImage.TYPE_BYTE_GRAY);
        stored.getRaster().setSample(3, 0, 0, 255);                       // top right corner
        BufferedImage upright = PhotoOrientation.upright(stored, jpeg(8));  // a quarter turn anticlockwise
        assertEquals(2, upright.getWidth());
        assertEquals(4, upright.getHeight());
        assertEquals(255, upright.getRaster().getSample(0, 0, 0));        // is now top left
    }

    @Test
    void leavesOtherFilesAlone() {
        BufferedImage image = new BufferedImage(4, 2, BufferedImage.TYPE_BYTE_GRAY);
        assertSame(image, PhotoOrientation.upright(image, jpeg(1)));
        assertSame(image, PhotoOrientation.upright(image, new byte[]{1, 2, 3}));
    }
}
