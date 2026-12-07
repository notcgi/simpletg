package org.telegram.ui.Stories.recorder;

import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Bounded waveform generation using the same platform codecs as playback. */
public final class SystemAudioWaveformLoader {
    private volatile boolean running = true;

    public SystemAudioWaveformLoader(String path, int count, Utilities.Callback2<short[], Integer> callback) {
        if (count <= 0) return;
        Utilities.phoneBookQueue.postRunnable(() -> decode(path, count, callback));
    }

    public void destroy() {
        // Must not queue cancellation behind the decode task itself.
        running = false;
    }

    private void decode(String path, int count, Utilities.Callback2<short[], Integer> callback) {
        if (!running) return;
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        try {
            extractor.setDataSource(path);
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String mime = candidate.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    format = candidate;
                    extractor.selectTrack(i);
                    break;
                }
            }
            if (format == null || !format.containsKey(MediaFormat.KEY_DURATION)) return;
            long durationUs = format.getLong(MediaFormat.KEY_DURATION);
            if (durationUs <= 0) return;
            decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            decoder.configure(format, null, null, 0);
            decoder.start();
            int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int encoding = AudioFormat.ENCODING_PCM_16BIT;
            short[] peaks = new short[count];
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputEnded = false;
            boolean outputEnded = false;
            long lastProgress = SystemClock.elapsedRealtime();
            while (running && !outputEnded) {
                if (!inputEnded) {
                    int index = decoder.dequeueInputBuffer(10000);
                    if (index >= 0) {
                        ByteBuffer input = decoder.getInputBuffer(index);
                        input.clear();
                        int size = extractor.readSampleData(input, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEnded = true;
                        } else {
                            decoder.queueInputBuffer(index, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                        lastProgress = SystemClock.elapsedRealtime();
                    }
                }
                int index = decoder.dequeueOutputBuffer(info, 10000);
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat output = decoder.getOutputFormat();
                    channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    sampleRate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    encoding = output.containsKey(MediaFormat.KEY_PCM_ENCODING) ? output.getInteger(MediaFormat.KEY_PCM_ENCODING) : AudioFormat.ENCODING_PCM_16BIT;
                    if (encoding != AudioFormat.ENCODING_PCM_16BIT && encoding != AudioFormat.ENCODING_PCM_FLOAT) return;
                } else if (index >= 0) {
                    try {
                        ByteBuffer output = decoder.getOutputBuffer(index);
                        if (output != null && info.size > 0 && channels > 0 && sampleRate > 0) {
                            output.order(ByteOrder.LITTLE_ENDIAN);
                            output.position(info.offset);
                            output.limit(info.offset + info.size);
                            int frameBytes = channels * (encoding == AudioFormat.ENCODING_PCM_FLOAT ? 4 : 2);
                            long frame = 0;
                            while (running && output.remaining() >= frameBytes) {
                                int peak = 0;
                                for (int c = 0; c < channels; c++) {
                                    int value = encoding == AudioFormat.ENCODING_PCM_FLOAT
                                        ? Math.round(Math.abs(output.getFloat()) * 32767) : Math.abs((int) output.getShort());
                                    peak = Math.max(peak, Math.min(32767, value));
                                }
                                long timeUs = Math.max(0, info.presentationTimeUs + frame++ * 1000000L / sampleRate);
                                int bin = (int) Math.min(count - 1, timeUs * count / durationUs);
                                peaks[bin] = (short) Math.max(peaks[bin], peak);
                            }
                        }
                        outputEnded = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                        lastProgress = SystemClock.elapsedRealtime();
                    } finally {
                        decoder.releaseOutputBuffer(index, false);
                    }
                }
                if (SystemClock.elapsedRealtime() - lastProgress > 5000) return;
            }
            if (running) AndroidUtilities.runOnUIThread(() -> {
                if (running) callback.run(peaks, peaks.length);
            });
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (decoder != null) decoder.release();
            extractor.release();
        }
    }
}
