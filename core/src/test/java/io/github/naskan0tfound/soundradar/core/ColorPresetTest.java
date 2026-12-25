package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The colorblind presets exist so that categories can be told apart; this checks that they can be,
 * by simulating each kind of color blindness and measuring how far apart the colors still are.
 */
public class ColorPresetTest {
    /** One category from each of the nine color groups of a preset. */
    private static final SoundType[] GROUPS = {
            SoundType.HOSTILE, SoundType.EXPLOSION, SoundType.FOOTSTEPS, SoundType.CHEST,
            SoundType.BLOCK_BREAK, SoundType.VEHICLE, SoundType.PASSIVE, SoundType.LAVA_FIRE, SoundType.OTHER};

    // Machado, Oliveira and Fernandes (2009), full severity, applied to linear RGB.
    private static final double[][] NORMAL = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
    private static final double[][] PROTAN = {
            {0.152286, 1.052583, -0.204868}, {0.114503, 0.786281, 0.099216}, {-0.003882, -0.048116, 1.051998}};
    private static final double[][] DEUTAN = {
            {0.367322, 0.860646, -0.227968}, {0.280085, 0.672501, 0.047413}, {-0.011820, 0.042940, 0.968881}};
    private static final double[][] TRITAN = {
            {1.255528, -0.076749, -0.178779}, {-0.078411, 0.930809, 0.147602}, {0.004733, 0.691367, 0.303900}};

    /** CIE76 color difference; about 2.3 is just noticeable, 25 and up is plainly a different color. */
    private static final double CLEARLY_DIFFERENT = 25.0;

    @Test
    public void deuteranopiaKeepsEveryGroupApartForDeuteranopes() {
        assertApart(ColorPreset.DEUTERANOPIA, DEUTAN, CLEARLY_DIFFERENT);
    }

    @Test
    public void protanopiaKeepsEveryGroupApartForProtanopes() {
        assertApart(ColorPreset.PROTANOPIA, PROTAN, CLEARLY_DIFFERENT);
    }

    @Test
    public void tritanopiaKeepsEveryGroupApartForTritanopes() {
        assertApart(ColorPreset.TRITANOPIA, TRITAN, CLEARLY_DIFFERENT);
    }

    @Test
    public void highContrastKeepsEveryGroupApart() {
        assertApart(ColorPreset.HIGH_CONTRAST, NORMAL, CLEARLY_DIFFERENT);
    }

    @Test
    public void defaultLookIsNeverTwoIdenticalColors() {
        assertApart(ColorPreset.FORTNITE, NORMAL, 15.0);
    }

    @Test
    public void everyPresetGivesEveryCategoryAnOpaqueRgbColor() {
        for (ColorPreset preset : ColorPreset.values()) {
            for (SoundType type : SoundType.values()) {
                int rgb = preset.rgb(type);
                assertEquals(preset + " " + type, rgb & 0xFFFFFF, rgb);
            }
        }
    }

    @Test
    public void theSimulationItselfCanTellAColorFromItsNeighbour() {
        // Guards the test: red and green must be far apart to normal eyes and close for a protanope.
        assertTrue(difference(0xFF0000, 0x00FF00, NORMAL) > 80);
        assertTrue(difference(0xFF0000, 0x00FF00, PROTAN) < difference(0xFF0000, 0x00FF00, NORMAL));
    }

    private static void assertApart(ColorPreset preset, double[][] vision, double minimum) {
        for (int a = 0; a < GROUPS.length; a++) {
            for (int b = a + 1; b < GROUPS.length; b++) {
                double gap = difference(preset.rgb(GROUPS[a]), preset.rgb(GROUPS[b]), vision);
                assertTrue(preset + ": " + GROUPS[a] + " and " + GROUPS[b] + " differ by only " + gap,
                        gap >= minimum);
            }
        }
    }

    private static double difference(int rgbA, int rgbB, double[][] vision) {
        double[] a = lab(simulate(rgbA, vision));
        double[] b = lab(simulate(rgbB, vision));
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }

    private static double[] simulate(int rgb, double[][] matrix) {
        double[] linear = {linear(rgb >> 16 & 0xFF), linear(rgb >> 8 & 0xFF), linear(rgb & 0xFF)};
        double[] out = new double[3];
        for (int row = 0; row < 3; row++) {
            double sum = 0;
            for (int column = 0; column < 3; column++) {
                sum += matrix[row][column] * linear[column];
            }
            out[row] = Math.max(0, Math.min(1, sum));
        }
        return out;
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double[] lab(double[] linearRgb) {
        double r = linearRgb[0];
        double g = linearRgb[1];
        double b = linearRgb[2];
        double x = 0.4124 * r + 0.3576 * g + 0.1805 * b;
        double y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double z = 0.0193 * r + 0.1192 * g + 0.9505 * b;
        double fx = pivot(x / 0.95047);
        double fy = pivot(y);
        double fz = pivot(z / 1.08883);
        return new double[] {116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double pivot(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116.0;
    }
}
