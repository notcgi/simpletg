package org.telegram.messenger.video;

import android.media.MediaCodecList;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;

import android.util.Log;
import org.telegram.ui.Components.voip.AnimatedFileInfo;

import java.io.FileInputStream;
import java.util.Arrays;

/** Metadata only: never opens a decoder or scans/decompresses video frames. */
public final class SystemVideoMetadata {
    private SystemVideoMetadata() {}

    public static boolean read(String path, long offset, int[] result) {
        Arrays.fill(result, 0);
        if (path == null || result.length < AnimatedFileInfo.PARAM_NUM_COUNT || offset < 0) {
            return false;
        }
        MediaExtractor extractor = new MediaExtractor();
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try (FileInputStream input = new FileInputStream(path)) {
            long length = input.getChannel().size() - offset;
            if (length <= 0) return false;
            extractor.setDataSource(input.getFD(), offset, length);
            retriever.setDataSource(input.getFD(), offset, length);
            result[AnimatedFileInfo.PARAM_NUM_DURATION] = number(retriever, MediaMetadataRetriever.METADATA_KEY_DURATION);
            result[AnimatedFileInfo.PARAM_NUM_ROTATION] = number(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            result[AnimatedFileInfo.PARAM_NUM_BITRATE] = number(retriever, MediaMetadataRetriever.METADATA_KEY_BITRATE);
            boolean video = false;
            boolean compatible = "video/mp4".equals(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE));
            MediaCodecList codecs = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    result[AnimatedFileInfo.PARAM_NUM_DURATION] = (int) Math.min(Integer.MAX_VALUE,
                        Math.max(result[AnimatedFileInfo.PARAM_NUM_DURATION], format.getLong(MediaFormat.KEY_DURATION) / 1000));
                }
                if (mime.startsWith("video/")) {
                    if (video) compatible = false;
                    video = true;
                    result[AnimatedFileInfo.PARAM_NUM_WIDTH] = format.getInteger(MediaFormat.KEY_WIDTH);
                    result[AnimatedFileInfo.PARAM_NUM_HEIGHT] = format.getInteger(MediaFormat.KEY_HEIGHT);
                    result[AnimatedFileInfo.PARAM_NUM_SUPPORTED_VIDEO_CODEC] = codecs.findDecoderForFormat(format) != null ? 1 : 0;
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        result[AnimatedFileInfo.PARAM_NUM_FRAMERATE] = frameRate(format);
                    }
                    // Other decodable formats use compatibility conversion before sending.
                    compatible &= "video/avc".equals(mime) || "video/hevc".equals(mime);
                } else if (mime.startsWith("audio/")) {
                    result[AnimatedFileInfo.PARAM_NUM_HAS_AUDIO] = 1;
                    result[AnimatedFileInfo.PARAM_NUM_SUPPORTED_AUDIO_CODEC] = codecs.findDecoderForFormat(format) != null ? 1 : 0;
                    compatible &= "audio/mp4a-latm".equals(mime);
                }
            }
            return video && compatible;
        } catch (Exception e) {
            Log.w("SystemVideoMetadata", "Cannot read video metadata", e);
            Arrays.fill(result, 0);
            return false;
        } finally {
            extractor.release();
            try { retriever.release(); } catch (Exception e) { Log.w("SystemVideoMetadata", "Cannot read video metadata", e); }
        }
    }

    public static boolean canSendOriginal(String path) {
        return read(path, 0, new int[AnimatedFileInfo.PARAM_NUM_COUNT]);
    }

    private static int frameRate(MediaFormat format) {
        try { return format.getInteger(MediaFormat.KEY_FRAME_RATE); }
        catch (ClassCastException e) { return Math.round(format.getFloat(MediaFormat.KEY_FRAME_RATE)); }
    }

    private static int number(MediaMetadataRetriever retriever, int key) {
        String value = retriever.extractMetadata(key);
        if (value == null) return 0;
        try { return (int) Math.min(Integer.MAX_VALUE, Math.max(0, Long.parseLong(value))); }
        catch (NumberFormatException e) { return 0; }
    }
}
