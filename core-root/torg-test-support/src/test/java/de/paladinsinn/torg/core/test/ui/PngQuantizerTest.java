/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PngQuantizerTest {
    @TempDir
    Path directory;

    /** A smooth gradient with far more than 256 colours plus a black and white text-like pattern. */
    private static BufferedImage gradient() {
        BufferedImage image = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 80; y++) {
            for (int x = 0; x < 120; x++) {
                image.setRGB(x, y, y < 10 ? (x % 2 == 0 ? 0x000000 : 0xFFFFFF)
                        : ((x * 2) << 16) | ((y * 3) << 8) | ((x + y) & 0xFF));
            }
        }
        return image;
    }

    @Test
    void reducesToThePaletteSize() {
        BufferedImage result = PngQuantizer.quantize(gradient(), 64);

        assertThat(result.getWidth()).isEqualTo(120);
        assertThat(result.getHeight()).isEqualTo(80);
        assertThat(result.getColorModel()).isInstanceOf(IndexColorModel.class);
        assertThat(((IndexColorModel) result.getColorModel()).getMapSize()).isLessThanOrEqualTo(64);
    }

    @Test
    void keepsTheTwoColoursOfTextExact() {
        BufferedImage result = PngQuantizer.quantize(gradient(), 256);

        assertThat(result.getRGB(0, 0) & 0xFFFFFF).isEqualTo(0x000000);
        assertThat(result.getRGB(1, 0) & 0xFFFFFF).isEqualTo(0xFFFFFF);
    }

    @Test
    void keepsAnImageWithFewColoursUnchanged() {
        BufferedImage image = new BufferedImage(4, 1, BufferedImage.TYPE_INT_RGB);
        int[] colours = {0x112233, 0x445566, 0x778899, 0x112233};
        for (int x = 0; x < 4; x++) {
            image.setRGB(x, 0, colours[x]);
        }

        BufferedImage result = PngQuantizer.quantize(image, 256);

        for (int x = 0; x < 4; x++) {
            assertThat(result.getRGB(x, 0) & 0xFFFFFF).isEqualTo(colours[x]);
        }
    }

    @Test
    void isDeterministic() {
        BufferedImage first = PngQuantizer.quantize(gradient(), 32);
        BufferedImage second = PngQuantizer.quantize(gradient(), 32);

        for (int y = 0; y < 80; y++) {
            for (int x = 0; x < 120; x++) {
                assertThat(second.getRGB(x, y)).isEqualTo(first.getRGB(x, y));
            }
        }
    }

    @Test
    void splitsAtTheEndOfASkewedBox() {
        // One colour dominates the population: the split must still leave two non-empty boxes.
        BufferedImage image = new BufferedImage(20, 1, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 20; x++) {
            image.setRGB(x, 0, x == 0 ? 0x000000 : x == 1 ? 0x101010 : 0xFFFFFF);
        }

        BufferedImage result = PngQuantizer.quantize(image, 2);

        assertThat(result.getRGB(5, 0) & 0xFFFFFF).isEqualTo(0xFFFFFF);
        assertThat(result.getRGB(0, 0) & 0xFFFFFF).isEqualTo(0x080808);
    }

    @Test
    void splitsAlongTheWidestChannel() {
        BufferedImage image = new BufferedImage(4, 1, BufferedImage.TYPE_INT_RGB);
        int[] colours = {0x000000, 0x000080, 0x000090, 0x0000FF};
        for (int x = 0; x < 4; x++) {
            image.setRGB(x, 0, colours[x]);
        }

        BufferedImage result = PngQuantizer.quantize(image, 2);

        assertThat(result.getRGB(0, 0) & 0xFFFFFF).isEqualTo(result.getRGB(1, 0) & 0xFFFFFF);
        assertThat(result.getRGB(2, 0) & 0xFFFFFF).isEqualTo(result.getRGB(3, 0) & 0xFFFFFF);
        assertThat(result.getRGB(0, 0)).isNotEqualTo(result.getRGB(3, 0));
    }

    @Test
    void refusesAPaletteOutsideTheLimits() {
        assertThatThrownBy(() -> PngQuantizer.quantize(gradient(), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PngQuantizer.quantize(gradient(), 257)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void makesAPngFileSmaller() throws IOException {
        Path file = directory.resolve("shot.png");
        ImageIO.write(gradient(), "png", file.toFile());
        long before = Files.size(file);

        PngQuantizer.quantize(file, 64);

        assertThat(Files.size(file)).isLessThan(before);
        BufferedImage read = ImageIO.read(file.toFile());
        assertThat(read.getWidth()).isEqualTo(120);
        assertThat(read.getColorModel()).isInstanceOf(IndexColorModel.class);
    }

    @Test
    void keepsSmallSaturatedPatchesInColour() {
        // A large noisy parchment-like area with a red and a blue patch of about 1 % of the image each.
        int width = 200;
        int height = 100;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        java.util.Random random = new java.util.Random(42);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int base = 200 + random.nextInt(40);
                image.setRGB(x, y, (base << 16) | ((base - 10 - random.nextInt(10)) << 8) | (base - 40));
            }
        }
        for (int y = 40; y < 50; y++) {
            for (int x = 20; x < 40; x++) {
                image.setRGB(x, y, 0xD02020);
                image.setRGB(x + 100, y, 0x2030C8);
            }
        }

        for (int colours : new int[]{64, 256}) {
            BufferedImage result = PngQuantizer.quantize(image, colours);

            assertThat(distance(mean(result, 20), 0xD02020)).isLessThan(30.0);
            assertThat(distance(mean(result, 120), 0x2030C8)).isLessThan(30.0);
        }
    }

    private static int[] mean(BufferedImage image, int left) {
        long red = 0;
        long green = 0;
        long blue = 0;
        for (int y = 40; y < 50; y++) {
            for (int x = left; x < left + 20; x++) {
                int rgb = image.getRGB(x, y);
                red += (rgb >> 16) & 0xFF;
                green += (rgb >> 8) & 0xFF;
                blue += rgb & 0xFF;
            }
        }
        return new int[]{(int) (red / 200), (int) (green / 200), (int) (blue / 200)};
    }

    private static double distance(int[] mean, int rgb) {
        double dr = mean[0] - ((rgb >> 16) & 0xFF);
        double dg = mean[1] - ((rgb >> 8) & 0xFF);
        double db = mean[2] - (rgb & 0xFF);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    @Test
    void refusesAFileThatIsNoImage() throws IOException {
        Path file = Files.writeString(directory.resolve("text.png"), "no image");

        assertThatThrownBy(() -> PngQuantizer.quantize(file, 64)).isInstanceOf(UncheckedIOException.class);
    }
}
