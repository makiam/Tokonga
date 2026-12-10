/* Copyright (C) 2026 - Fork Avanzato Art of Illusion by Leope

   This program is free software; you can redistribute it and/or modify it under the
   terms of the GNU General Public License as published by the Free Software
   Foundation; either version 2 of the License, or (at your option) any later version.

   This program is distributed in the hope that it will be useful, but WITHOUT ANY
   WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
   PARTICULAR PURPOSE.  See the GNU General Public License for more details. */

package artofillusion.image.filter;

import artofillusion.*;
import artofillusion.image.*;
import artofillusion.math.*;
import artofillusion.object.*;
import artofillusion.ui.*;

import java.io.*;

/**
 * Filtro ottico di diffrazione dell'apertura (Diffraction Spikes & Airy Halo):
 * simula la diffrazione di Fraunhofer sui picchi HDR causata dalle lamelle del diaframma
 * o da aperture circolari/telescopiche, con dispersione spettrale cromatica realistica.
 */

/*
 * Optical diffraction filter for the aperture (Diffraction Spikes & Airy Halo):
 * simulates Fraunhofer diffraction on HDR highlights caused by the aperture blades
 * or by circular/telescopic apertures, with realistic chromatic spectral dispersion.
 */
public class DiffractionFilter extends ImageFilter {
    public static final String SHAPE_6_BLADES = "6 Blades (6 Spikes)";
    public static final String SHAPE_8_BLADES = "8 Blades (8 Spikes)";
    public static final String SHAPE_5_BLADES = "5 Blades (10 Spikes)";
    public static final String SHAPE_7_BLADES = "7 Blades (14 Spikes)";
    public static final String SHAPE_4_BLADES = "4 Blades (4 Spikes)";
    public static final String SHAPE_ANAMORPHIC = "Anamorphic (Horizontal)";
    public static final String SHAPE_TELESCOPE = "Telescope (Spider Cross)";
    public static final String SHAPE_CIRCULAR = "Circular (Airy Halo)";

    private static final String[] SHAPES = new String[]{
            SHAPE_6_BLADES,
            SHAPE_8_BLADES,
            SHAPE_5_BLADES,
            SHAPE_7_BLADES,
            SHAPE_4_BLADES,
            SHAPE_ANAMORPHIC,
            SHAPE_TELESCOPE,
            SHAPE_CIRCULAR
    };

    public DiffractionFilter() {
        super();
    }

    @Override
    public String getName() {
        return "Aperture Diffraction";
    }

    @Override
    public int getDesiredComponents() {
        return ComplexImage.RED + ComplexImage.GREEN + ComplexImage.BLUE;
    }

    @Override
    public Property[] getProperties() {
        return new Property[]{
                new Property("Aperture Shape", SHAPES, SHAPE_6_BLADES),
                new Property("Spike Length", 0.01, 1.0, 0.20),
                new Property("Intensity", 0.0, 5.0, 0.60),
                new Property("HDR Threshold", 0.1, 50.0, 1.0),
                new Property("Rotation Angle", -90.0, 90.0, 0.0),
                new Property("Spectral Dispersion", 0.0, 1.0, 0.60)
        };
    }

    @Override
    public void filterImage(ComplexImage image, Scene scene, SceneCamera camera, CoordinateSystem cameraPos) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        String shape = (String) getPropertyValue(0);
        double radiusFrac = ((Number) getPropertyValue(1)).doubleValue();
        float intensity = ((Number) getPropertyValue(2)).floatValue();
        float threshold = ((Number) getPropertyValue(3)).floatValue();
        double rotAngleDeg = ((Number) getPropertyValue(4)).doubleValue();
        double dispersion = ((Number) getPropertyValue(5)).doubleValue();

        if (intensity <= 0.0f || radiusFrac <= 0.0) {
            return;
        }

        Thread currentThread = Thread.currentThread();
        int total = width * height;
        float[] red = new float[total];
        float[] green = new float[total];
        float[] blue = new float[total];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int idx = x + y * width;
                red[idx] = image.getPixelComponent(x, y, ComplexImage.RED);
                green[idx] = image.getPixelComponent(x, y, ComplexImage.GREEN);
                blue[idx] = image.getPixelComponent(x, y, ComplexImage.BLUE);
            }
        }

        // Configurazione angolare delle razze di diffrazione
        double rotRad = rotAngleDeg * Math.PI / 180.0;
        double[] spikeAngles;
        boolean drawHalo = false;

        switch (shape) {
            case SHAPE_6_BLADES ->
                    spikeAngles = new double[]{rotRad, rotRad + Math.PI / 3.0, rotRad + 2.0 * Math.PI / 3.0};
            case SHAPE_8_BLADES ->
                    spikeAngles = new double[]{rotRad, rotRad + Math.PI / 4.0, rotRad + Math.PI / 2.0, rotRad + 3.0 * Math.PI / 4.0};
            case SHAPE_5_BLADES -> spikeAngles = new double[]{
                    rotRad,
                    rotRad + Math.PI / 5.0,
                    rotRad + 2.0 * Math.PI / 5.0,
                    rotRad + 3.0 * Math.PI / 5.0,
                    rotRad + 4.0 * Math.PI / 5.0
            };
            case SHAPE_7_BLADES -> spikeAngles = new double[]{
                    rotRad,
                    rotRad + Math.PI / 7.0,
                    rotRad + 2.0 * Math.PI / 7.0,
                    rotRad + 3.0 * Math.PI / 7.0,
                    rotRad + 4.0 * Math.PI / 7.0,
                    rotRad + 5.0 * Math.PI / 7.0,
                    rotRad + 6.0 * Math.PI / 7.0
            };
            case SHAPE_4_BLADES -> spikeAngles = new double[]{rotRad, rotRad + Math.PI / 2.0};
            case SHAPE_ANAMORPHIC -> spikeAngles = new double[]{rotRad};
            case SHAPE_TELESCOPE -> {
                spikeAngles = new double[]{rotRad, rotRad + Math.PI / 2.0};
                drawHalo = true;
            }
            default -> {
                // SHAPE_CIRCULAR
                spikeAngles = new double[0];
                drawHalo = true;
            }
        }

        double baseRadiusPix = radiusFrac * height;
        // Dispersione spettrale di Fraunhofer: lambda_red > lambda_green > lambda_blue
        double rMaxR = baseRadiusPix * (1.0 + 0.28 * dispersion);
        double rMaxG = baseRadiusPix;
        double rMaxB = Math.max(1.0, baseRadiusPix * (1.0 - 0.22 * dispersion));
        double rMaxMax = Math.max(rMaxR, Math.max(rMaxG, rMaxB));

        float numLines = Math.max(1.0f, (float) (spikeAngles.length * 2));
        float spikeWeight = (intensity * 0.08f) / numLines;
        float haloWeight = intensity * 0.04f;

        // Scansione e tracciamento delle figure di diffrazione sui picchi HDR
        for (int y = 0; y < height; y++) {
            if (currentThread.isInterrupted()) {
                return;
            }

            for (int x = 0; x < width; x++) {
                int idx = x + y * width;
                float rVal = red[idx];
                float gVal = green[idx];
                float bVal = blue[idx];
                float maxVal = Math.max(rVal, Math.max(gVal, bVal));

                if (maxVal <= threshold) {
                    continue;
                }

                float excess = maxVal - threshold;
                float srcR = rVal * (excess / maxVal);
                float srcG = gVal * (excess / maxVal);
                float srcB = bVal * (excess / maxVal);

                // 1. Tracciamento razze direzionali (Spikes)
                for (int a = 0; a < spikeAngles.length; a++) {
                    double angle = spikeAngles[a];
                    double cosA = Math.cos(angle);
                    double sinA = Math.sin(angle);

                    // Ciascun angolo genera due raggi opposti (+dir e -dir)
                    traceSpikeRay(x, y, cosA, sinA, srcR, srcG, srcB, spikeWeight, rMaxR, rMaxG, rMaxB, rMaxMax, dispersion, red, green, blue, width, height);
                    traceSpikeRay(x, y, -cosA, -sinA, srcR, srcG, srcB, spikeWeight, rMaxR, rMaxG, rMaxB, rMaxMax, dispersion, red, green, blue, width, height);
                }

                // 2. Anelli concentrici (Airy Halo per telescopi e diaframmi circolari)
                if (drawHalo) {
                    traceAiryRing(x, y, baseRadiusPix * 0.18, srcR, srcG, srcB, haloWeight * 0.6f, dispersion, red, green, blue, width, height);
                    traceAiryRing(x, y, baseRadiusPix * 0.35, srcR, srcG, srcB, haloWeight * 0.3f, dispersion, red, green, blue, width, height);
                }
            }
        }

        image.setComponentValues(ComplexImage.RED, red);
        image.setComponentValues(ComplexImage.GREEN, green);
        image.setComponentValues(ComplexImage.BLUE, blue);
    }

    /**
     * Traccia una singola razza con campionamento sub-pixel bilineare e frange spettrali.
     */
    private void traceSpikeRay(int x0, int y0, double dirX, double dirY, float srcR, float srcG, float srcB, float weight, double rMaxR, double rMaxG, double rMaxB, double rMaxMax, double dispersion, float[] red, float[] green, float[] blue, int width, int height) {
        double stepSize = 0.75;
        int numSteps = (int) (rMaxMax / stepSize);

        for (int k = 1; k <= numSteps; k++) {
            double dist = k * stepSize;
            double px = x0 + dist * dirX;
            double py = y0 + dist * dirY;

            if (px < 0.0 || px >= width - 1 || py < 0.0 || py >= height - 1) {
                break;
            }

            // Caduta fotometrica fisica 1/r con termine di smorzamento
            float tR = (float) (dist / rMaxR);
            float tG = (float) (dist / rMaxG);
            float tB = (float) (dist / rMaxB);

            float fR = (tR < 1.0f) ? (float) (Math.pow(1.0 - tR, 2.0) / (1.0 + dist * 0.08)) : 0.0f;
            float fG = (tG < 1.0f) ? (float) (Math.pow(1.0 - tG, 2.0) / (1.0 + dist * 0.08)) : 0.0f;
            float fB = (tB < 1.0f) ? (float) (Math.pow(1.0 - tB, 2.0) / (1.0 + dist * 0.08)) : 0.0f;

            // Modulazione delle frange d'interferenza: frequenza piu alta per lunghezze d'onda piu corte
            if (dispersion > 0.001) {
                float fringeR = (float) (1.0 + 0.35 * dispersion * Math.cos(dist * 0.28));
                float fringeG = (float) (1.0 + 0.35 * dispersion * Math.cos(dist * 0.34));
                float fringeB = (float) (1.0 + 0.35 * dispersion * Math.cos(dist * 0.42));
                fR *= Math.max(0.0f, fringeR);
                fG *= Math.max(0.0f, fringeG);
                fB *= Math.max(0.0f, fringeB);
            }

            float addR = srcR * weight * fR;
            float addG = srcG * weight * fG;
            float addB = srcB * weight * fB;

            if (addR <= 0.0f && addG <= 0.0f && addB <= 0.0f) {
                continue;
            }

            // Splatting bilineare anti-aliasing sui 4 pixel adiacenti
            int ix = (int) px;
            int iy = (int) py;
            float fx = (float) (px - ix);
            float fy = (float) (py - iy);

            float w00 = (1.0f - fx) * (1.0f - fy);
            float w10 = fx * (1.0f - fy);
            float w01 = (1.0f - fx) * fy;
            float w11 = fx * fy;

            int idx00 = ix + iy * width;
            int idx10 = (ix + 1) + iy * width;
            int idx01 = ix + (iy + 1) * width;
            int idx11 = (ix + 1) + (iy + 1) * width;

            red[idx00] += addR * w00;
            green[idx00] += addG * w00;
            blue[idx00] += addB * w00;
            red[idx10] += addR * w10;
            green[idx10] += addG * w10;
            blue[idx10] += addB * w10;
            red[idx01] += addR * w01;
            green[idx01] += addG * w01;
            blue[idx01] += addB * w01;
            red[idx11] += addR * w11;
            green[idx11] += addG * w11;
            blue[idx11] += addB * w11;
        }
    }

    /**
     * Genera anelli di diffrazione circolari (Airy disk) con dispersione cromatica.
     */
    private void traceAiryRing(int x0, int y0, double ringRadius, float srcR, float srcG, float srcB, float weight, double dispersion, float[] red, float[] green, float[] blue, int width, int height) {
        if (ringRadius < 2.0) {
            return;
        }

        int steps = (int) Math.max(24, Math.min(360, 2.0 * Math.PI * ringRadius));
        double stepAngle = 2.0 * Math.PI / steps;

        double radR = ringRadius * (1.0 + 0.15 * dispersion);
        double radG = ringRadius;
        double radB = Math.max(1.0, ringRadius * (1.0 - 0.12 * dispersion));

        for (int i = 0; i < steps; i++) {
            double phi = i * stepAngle;
            double cosP = Math.cos(phi);
            double sinP = Math.sin(phi);

            splatChromaticPoint(x0 + radR * cosP, y0 + radR * sinP, srcR * weight, 0.0f, 0.0f, red, green, blue, width, height);
            splatChromaticPoint(x0 + radG * cosP, y0 + radG * sinP, 0.0f, srcG * weight, 0.0f, red, green, blue, width, height);
            splatChromaticPoint(x0 + radB * cosP, y0 + radB * sinP, 0.0f, 0.0f, srcB * weight, red, green, blue, width, height);
        }
    }

    private void splatChromaticPoint(double px, double py, float addR, float addG, float addB, float[] red, float[] green, float[] blue, int width, int height) {
        if (px < 0.0 || px >= width - 1 || py < 0.0 || py >= height - 1) {
            return;
        }

        int ix = (int) px;
        int iy = (int) py;
        float fx = (float) (px - ix);
        float fy = (float) (py - iy);

        float w00 = (1.0f - fx) * (1.0f - fy);
        float w10 = fx * (1.0f - fy);
        float w01 = (1.0f - fx) * fy;
        float w11 = fx * fy;

        int idx00 = ix + iy * width;
        int idx10 = (ix + 1) + iy * width;
        int idx01 = ix + (iy + 1) * width;
        int idx11 = (ix + 1) + (iy + 1) * width;

        if (addR > 0.0f) {
            red[idx00] += addR * w00;
            red[idx10] += addR * w10;
            red[idx01] += addR * w01;
            red[idx11] += addR * w11;
        }
        if (addG > 0.0f) {
            green[idx00] += addG * w00;
            green[idx10] += addG * w10;
            green[idx01] += addG * w01;
            green[idx11] += addG * w11;
        }
        if (addB > 0.0f) {
            blue[idx00] += addB * w00;
            blue[idx10] += addB * w10;
            blue[idx01] += addB * w01;
            blue[idx11] += addB * w11;
        }
    }

    @Override
    public void writeToStream(DataOutputStream out, Scene theScene) throws IOException {
        int shapeIndex = 0;
        Object shapeVal = getPropertyValue(0);
        for (int i = 0; i < SHAPES.length; i++) {
            if (SHAPES[i].equals(shapeVal)) {
                shapeIndex = i;
            }
        }
        out.writeInt(shapeIndex);
        out.writeDouble(((Number) getPropertyValue(1)).doubleValue());
        out.writeDouble(((Number) getPropertyValue(2)).doubleValue());
        out.writeDouble(((Number) getPropertyValue(3)).doubleValue());
        out.writeDouble(((Number) getPropertyValue(4)).doubleValue());
        out.writeDouble(((Number) getPropertyValue(5)).doubleValue());
    }

    @Override
    public void initFromStream(DataInputStream in, Scene theScene) throws IOException {
        int shapeIndex = in.readInt();
        if (shapeIndex < 0 || shapeIndex >= SHAPES.length) {
            shapeIndex = 0;
        }
        setPropertyValue(0, SHAPES[shapeIndex]);
        setPropertyValue(1, in.readDouble());
        setPropertyValue(2, in.readDouble());
        setPropertyValue(3, in.readDouble());
        setPropertyValue(4, in.readDouble());
        setPropertyValue(5, in.readDouble());
    }
}
