/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reduces the size of a PNG file by reducing its colours to a palette (median cut), in pure Java (ADR-058).
 *
 * <p>A screenshot of a page has few distinct colours apart from the smoothing of the text and the noise of
 * textures, so a
 * palette of 64 colours keeps the text legible and makes the file much smaller. The result is deterministic: the
 * same image always gives the same palette. Transparency is ignored; a screenshot of a page is opaque.</p>
 */
public final class PngQuantizer {
    /** The largest palette of an indexed PNG. */
    public static final int MAX_COLOURS = 256;


    private static final int RESERVE_DIVISOR = 4;
    private static final int RED = 16;
    private static final int GREEN = 8;
    private static final int BLUE = 0;
    private static final int[] CHANNELS = {RED, GREEN, BLUE};
    private static final int CHANNEL_MASK = 0xFF;
    private static final int COLOUR_MASK = 0xFFFFFF;

    private PngQuantizer() {
    }

    /**
     * Rewrites a PNG file with a palette of at most {@code maxColours} colours.
     *
     * @param file       the PNG file
     * @param maxColours the size of the palette, from 2 to {@value #MAX_COLOURS}
     * @throws UncheckedIOException if the file cannot be read or written, or is not an image
     */
    public static void quantize(Path file, int maxColours) {
        try {
            BufferedImage source = ImageIO.read(file.toFile());
            if (source == null) {
                throw new IOException("Not an image: " + file);
            }
            ImageIO.write(quantize(source, maxColours), "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Reduces the colours of an image.
     *
     * @param source     the image
     * @param maxColours the size of the palette, from 2 to {@value #MAX_COLOURS}
     * @return an indexed image with at most {@code maxColours} colours
     */
    public static BufferedImage quantize(BufferedImage source, int maxColours) {
        if (maxColours < 2 || maxColours > MAX_COLOURS) {
            throw new IllegalArgumentException("The palette needs 2 to " + MAX_COLOURS + " colours: " + maxColours);
        }
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);

        TreeMap<Integer, Integer> histogram = new TreeMap<>();
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] &= COLOUR_MASK;
            histogram.merge(pixels[i], 1, Integer::sum);
        }
        int[] palette = palette(histogram, maxColours);
        // Similar colours get neighbouring indexes, which the PNG compression exploits.
        Arrays.sort(palette);

        Map<Integer, Integer> indexOf = new HashMap<>();
        for (int colour : histogram.keySet()) {
            indexOf.put(colour, nearest(palette, colour, palette.length));
        }

        byte[] red = new byte[palette.length];
        byte[] green = new byte[palette.length];
        byte[] blue = new byte[palette.length];
        for (int i = 0; i < palette.length; i++) {
            red[i] = (byte) channel(palette[i], RED);
            green[i] = (byte) channel(palette[i], GREEN);
            blue[i] = (byte) channel(palette[i], BLUE);
        }
        IndexColorModel model = new IndexColorModel(Byte.SIZE, palette.length, red, green, blue);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_INDEXED, model);
        byte[] data = ((java.awt.image.DataBufferByte) result.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < pixels.length; i++) {
            data[i] = (byte) (int) indexOf.get(pixels[i]);
        }
        return result;
    }

    private static int[] palette(TreeMap<Integer, Integer> histogram, int maxColours) {
        if (histogram.size() <= maxColours) {
            return histogram.keySet().stream().mapToInt(Integer::intValue).toArray();
        }
        List<List<Map.Entry<Integer, Integer>>> boxes = new ArrayList<>();
        boxes.add(new ArrayList<>(histogram.entrySet()));
        // A quarter of the palette is reserved for colours that the median cut leaves far away: small areas of a
        // saturated colour have too few pixels to win a box of their own.
        int reserve = maxColours / RESERVE_DIVISOR;
        while (boxes.size() < maxColours - reserve) {
            // There are more colours than boxes, so a box with more than one colour always exists.
            List<Map.Entry<Integer, Integer>> box = boxes.stream().filter(b -> b.size() > 1)
                    .max(Comparator.comparingLong(PngQuantizer::population)).orElseThrow();
            boxes.remove(box);
            split(box, boxes);
        }
        int[] palette = Arrays.copyOf(boxes.stream().mapToInt(PngQuantizer::average).toArray(),
                boxes.size() + reserve);
        addFarColours(histogram, palette, boxes.size());
        return palette;
    }

    /** Fills the palette from {@code from} on with the colours that have the largest weighted error. */
    private static void addFarColours(TreeMap<Integer, Integer> histogram, int[] palette, int from) {
        int[] colours = histogram.keySet().stream().mapToInt(Integer::intValue).toArray();
        double[] weight = histogram.values().stream().mapToDouble(Math::sqrt).toArray();
        long[] error = new long[colours.length];
        for (int i = 0; i < colours.length; i++) {
            error[i] = distance(palette[nearest(palette, colours[i], from)], colours[i]);
        }
        for (int next = from; next < palette.length; next++) {
            int worst = 0;
            for (int i = 1; i < colours.length; i++) {
                if (error[i] * weight[i] > error[worst] * weight[worst]) {
                    worst = i;
                }
            }
            palette[next] = colours[worst];
            for (int i = 0; i < colours.length; i++) {
                error[i] = Math.min(error[i], distance(colours[worst], colours[i]));
            }
        }
    }

    private static void split(List<Map.Entry<Integer, Integer>> box, List<List<Map.Entry<Integer, Integer>>> boxes) {
        int shift = widestChannelShift(box);
        List<Map.Entry<Integer, Integer>> sorted = new ArrayList<>(box);
        sorted.sort(Comparator.<Map.Entry<Integer, Integer>>comparingInt(e -> channel(e.getKey(), shift))
                .thenComparingInt(Map.Entry::getKey));
        long half = population(sorted) / 2;
        long seen = 0;
        int cut = 0;
        while (cut < sorted.size() - 1) {
            seen += sorted.get(cut).getValue();
            cut++;
            if (seen >= half) {
                break;
            }
        }
        boxes.add(new ArrayList<>(sorted.subList(0, cut)));
        boxes.add(new ArrayList<>(sorted.subList(cut, sorted.size())));
    }

    private static int widestChannelShift(List<Map.Entry<Integer, Integer>> box) {
        int bestShift = RED;
        int bestRange = -1;
        for (int shift : CHANNELS) {
            int min = CHANNEL_MASK;
            int max = 0;
            for (Map.Entry<Integer, Integer> entry : box) {
                int value = channel(entry.getKey(), shift);
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
            if (max - min > bestRange) {
                bestRange = max - min;
                bestShift = shift;
            }
        }
        return bestShift;
    }

    private static long population(List<Map.Entry<Integer, Integer>> box) {
        long sum = 0;
        for (Map.Entry<Integer, Integer> entry : box) {
            sum += entry.getValue();
        }
        return sum;
    }

    private static int average(List<Map.Entry<Integer, Integer>> box) {
        long sum = population(box);
        long red = 0;
        long green = 0;
        long blue = 0;
        for (Map.Entry<Integer, Integer> entry : box) {
            long count = entry.getValue();
            red += channel(entry.getKey(), RED) * count;
            green += channel(entry.getKey(), GREEN) * count;
            blue += channel(entry.getKey(), BLUE) * count;
        }
        return (int) ((red + sum / 2) / sum) << RED | (int) ((green + sum / 2) / sum) << GREEN
                | (int) ((blue + sum / 2) / sum) << BLUE;
    }

    private static int nearest(int[] palette, int colour, int size) {
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < size; i++) {
            long distance = distance(palette[i], colour);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private static long distance(int first, int second) {
        long dr = channel(first, RED) - channel(second, RED);
        long dg = channel(first, GREEN) - channel(second, GREEN);
        long db = channel(first, BLUE) - channel(second, BLUE);
        return dr * dr + dg * dg + db * db;
    }

    private static int channel(int colour, int shift) {
        return (colour >> shift) & CHANNEL_MASK;
    }
}
