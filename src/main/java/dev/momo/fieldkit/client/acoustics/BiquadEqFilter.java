package dev.momo.fieldkit.client.acoustics;

import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

/**
 * Pure-Java 6-band studio parametric Biquad EQ (Robert Bristow-Johnson Audio EQ Cookbook).
 * Supports both static 16-bit PCM SoundBuffers (Mono/Stereo) and live streaming AudioStreams
 * while preserving 100% of OpenAL Soft HRTF 3D spatialization.
 */
public final class BiquadEqFilter {
    private static final double TWO_PI = Math.PI * 2.0;

    private final double[] b0, b1, b2, a1, a2;
    private final int bandCount;

    private BiquadEqFilter(double[] b0, double[] b1, double[] b2, double[] a1, double[] a2) {
        this.b0 = b0;
        this.b1 = b1;
        this.b2 = b2;
        this.a1 = a1;
        this.a2 = a2;
        this.bandCount = b0.length;
    }

    public static BiquadEqFilter compile(List<AcousticProfile.Band> bands, float sampleRate) {
        float fs = Math.max(8000.0f, sampleRate);
        int n = bands.size();
        double[] b0 = new double[n], b1 = new double[n], b2 = new double[n];
        double[] a1 = new double[n], a2 = new double[n];

        for (int i = 0; i < n; i++) {
            AcousticProfile.Band band = bands.get(i);
            double f0 = Math.max(20.0, Math.min(band.freqHz(), fs * 0.45));
            double q = Math.max(0.15, band.q());
            double w0 = TWO_PI * f0 / fs;
            double cosW0 = Math.cos(w0);
            double sinW0 = Math.sin(w0);
            double alpha = sinW0 / (2.0 * q);
            double A = Math.pow(10.0, band.gainDb() / 40.0);

            double cb0, cb1, cb2, ca0, ca1, ca2;
            switch (band.type()) {
                case LOW_SHELF -> {
                    double twoSqrtAAlpha = 2.0 * Math.sqrt(A) * (sinW0 / 2.0 * Math.sqrt((A + 1.0 / A) * (1.0 / q - 1.0) + 2.0));
                    if (Double.isNaN(twoSqrtAAlpha)) twoSqrtAAlpha = 2.0 * Math.sqrt(A) * alpha;
                    cb0 = A * ((A + 1.0) - (A - 1.0) * cosW0 + twoSqrtAAlpha);
                    cb1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosW0);
                    cb2 = A * ((A + 1.0) - (A - 1.0) * cosW0 - twoSqrtAAlpha);
                    ca0 = (A + 1.0) + (A - 1.0) * cosW0 + twoSqrtAAlpha;
                    ca1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosW0);
                    ca2 = (A + 1.0) + (A - 1.0) * cosW0 - twoSqrtAAlpha;
                }
                case HIGH_SHELF -> {
                    double twoSqrtAAlpha = 2.0 * Math.sqrt(A) * (sinW0 / 2.0 * Math.sqrt((A + 1.0 / A) * (1.0 / q - 1.0) + 2.0));
                    if (Double.isNaN(twoSqrtAAlpha)) twoSqrtAAlpha = 2.0 * Math.sqrt(A) * alpha;
                    cb0 = A * ((A + 1.0) + (A - 1.0) * cosW0 + twoSqrtAAlpha);
                    cb1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosW0);
                    cb2 = A * ((A + 1.0) + (A - 1.0) * cosW0 - twoSqrtAAlpha);
                    ca0 = (A + 1.0) - (A - 1.0) * cosW0 + twoSqrtAAlpha;
                    ca1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosW0);
                    ca2 = (A + 1.0) - (A - 1.0) * cosW0 - twoSqrtAAlpha;
                }
                case HIGH_PASS -> {
                    cb0 = (1.0 + cosW0) * 0.5;
                    cb1 = -(1.0 + cosW0);
                    cb2 = (1.0 + cosW0) * 0.5;
                    ca0 = 1.0 + alpha;
                    ca1 = -2.0 * cosW0;
                    ca2 = 1.0 - alpha;
                }
                case LOW_PASS -> {
                    cb0 = (1.0 - cosW0) * 0.5;
                    cb1 = 1.0 - cosW0;
                    cb2 = (1.0 - cosW0) * 0.5;
                    ca0 = 1.0 + alpha;
                    ca1 = -2.0 * cosW0;
                    ca2 = 1.0 - alpha;
                }
                case PEAKING -> {
                    cb0 = 1.0 + alpha * A;
                    cb1 = -2.0 * cosW0;
                    cb2 = 1.0 - alpha * A;
                    ca0 = 1.0 + alpha / A;
                    ca1 = -2.0 * cosW0;
                    ca2 = 1.0 - alpha / A;
                }
                default -> {
                    cb0 = 1.0; cb1 = 0.0; cb2 = 0.0; ca0 = 1.0; ca1 = 0.0; ca2 = 0.0;
                }
            }
            double invA0 = 1.0 / ca0;
            b0[i] = cb0 * invA0;
            b1[i] = cb1 * invA0;
            b2[i] = cb2 * invA0;
            a1[i] = ca1 * invA0;
            a2[i] = ca2 * invA0;
        }
        return new BiquadEqFilter(b0, b1, b2, a1, a2);
    }

    /** Stateful Direct Form II Transposed processor for a single stream/buffer. */
    public State newState(int channels) {
        return new State(Math.max(1, channels));
    }

    public final class State {
        private final int channels;
        private final double[] z1;
        private final double[] z2;

        State(int channels) {
            this.channels = channels;
            this.z1 = new double[bandCount * channels];
            this.z2 = new double[bandCount * channels];
        }

        public void processPcm16(byte[] src, int len, ByteBuffer dst, boolean bigEndian) {
            int sampleCount = len / 2;
            for (int s = 0; s < sampleCount; s++) {
                int bi = s * 2;
                int raw = bigEndian
                    ? ((src[bi] << 8) | (src[bi + 1] & 0xFF))
                    : ((src[bi + 1] << 8) | (src[bi] & 0xFF));
                double x = raw / 32768.0;
                int ch = s % channels;
                int base = ch * bandCount;
                for (int k = 0; k < bandCount; k++) {
                    int idx = base + k;
                    double y = b0[k] * x + z1[idx];
                    z1[idx] = b1[k] * x - a1[k] * y + z2[idx];
                    z2[idx] = b2[k] * x - a2[k] * y;
                    x = y;
                }
                double out = softLimit(x);
                short pcm = (short) Math.max(-32768, Math.min(32767, (int) Math.round(out * 32767.0)));
                if (bigEndian) {
                    dst.put((byte) ((pcm >> 8) & 0xFF));
                    dst.put((byte) (pcm & 0xFF));
                } else {
                    dst.put((byte) (pcm & 0xFF));
                    dst.put((byte) ((pcm >> 8) & 0xFF));
                }
            }
        }
    }

    /** Smooth soft-clipper above ±0.88 so boosted EQ bands remain clean and punchy with zero harsh digital clipping. */
    private static double softLimit(double x) {
        double abs = Math.abs(x);
        if (abs <= 0.88) return x;
        double excess = (abs - 0.88) / 0.12;
        double shaped = 0.88 + 0.118 * Math.tanh(excess);
        return x < 0.0 ? -shaped : shaped;
    }

    /** Processes an entire static 16-bit PCM byte array into a direct ByteBuffer ready for OpenAL alBufferData. */
    public ByteBuffer processStatic(byte[] pcmBytes, AudioFormat format) {
        ByteBuffer out = BufferUtils.createByteBuffer(pcmBytes.length);
        out.order(format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        if (format.getSampleSizeInBits() == 16) {
            newState(format.getChannels()).processPcm16(pcmBytes, pcmBytes.length, out, format.isBigEndian());
        } else {
            out.put(pcmBytes);
        }
        out.flip();
        return out;
    }

    /** Live streaming wrapper that applies the 6-band Biquad EQ chunk-by-chunk to streaming AudioStreams. */
    public static final class EqAudioStream implements AudioStream {
        private final AudioStream delegate;
        private final AudioFormat format;
        private final State state;
        private final boolean supported;

        public EqAudioStream(AudioStream delegate, List<AcousticProfile.Band> bands) {
            this.delegate = delegate;
            this.format = delegate.getFormat();
            this.supported = format.getSampleSizeInBits() == 16 && !bands.isEmpty();
            this.state = supported ? compile(bands, format.getSampleRate()).newState(format.getChannels()) : null;
        }

        @Override public AudioFormat getFormat() { return format; }

        @Override
        public ByteBuffer read(int size) throws IOException {
            ByteBuffer raw = delegate.read(size);
            if (!supported || raw == null || !raw.hasRemaining()) return raw;
            int len = raw.remaining();
            byte[] tmp = new byte[len];
            raw.get(tmp);
            ByteBuffer filtered = BufferUtils.createByteBuffer(len);
            filtered.order(format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
            state.processPcm16(tmp, len, filtered, format.isBigEndian());
            filtered.flip();
            return filtered;
        }

        @Override public void close() throws IOException { delegate.close(); }
    }
}
