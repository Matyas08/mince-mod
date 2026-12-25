package cz.mince.client;

import cz.mince.picture.PictureNet;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;

/** Načte fotku z disku a zmenší ji tak, aby se dala poslat ostatním hráčům. */
final class PictureFile {
    private PictureFile() {}

    static byte[] prepare(File file) throws IOException {
        BufferedImage image = read(file);
        double scale = Math.min(1, (double) PictureNet.MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        for (int attempt = 0; attempt < 12; attempt++) {
            BufferedImage small = resize(image, Math.max(1, (int) Math.round(image.getWidth() * scale)), Math.max(1, (int) Math.round(image.getHeight() * scale)));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(small, "png", out);
            if (out.size() <= PictureNet.MAX_BYTES) return out.toByteArray();
            scale *= 0.85;
        }
        throw new IOException("obrazek je moc velky");
    }

    /** Obří fotky se čtou rovnou zmenšené, aby hře nedošla paměť. */
    private static BufferedImage read(File file) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) throw new IOException("neznamy obrazek");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(reader.getWidth(0), reader.getHeight(0)) / (PictureNet.MAX_SIDE * 3));
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Zmenšuje postupně po polovinách, jinak by fotka byla zrnitá. */
    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage now = image;
        int w = image.getWidth(), h = image.getHeight();
        do {
            w = Math.max(width, w / 2);
            h = Math.max(height, h / 2);
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(now, 0, 0, w, h, null);
            g.dispose();
            now = next;
        } while (w > width || h > height);
        return now;
    }
}
