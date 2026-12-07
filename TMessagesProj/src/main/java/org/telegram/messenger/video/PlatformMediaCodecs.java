package org.telegram.messenger.video;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.os.Build;

import java.io.IOException;
import java.util.ArrayList;

/** Platform-only codec selection, including profile, level and size checks. */
public final class PlatformMediaCodecs {
    private PlatformMediaCodecs() {}

    public static MediaCodec createDecoder(MediaFormat format) throws IOException {
        String mime = format.getString(MediaFormat.KEY_MIME);
        ArrayList<MediaCodecInfo> candidates = new ArrayList<>();
        for (MediaCodecInfo codec : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
            if (codec.isEncoder() || Build.VERSION.SDK_INT >= 29 && codec.isAlias()) continue;
            try {
                if (codec.getCapabilitiesForType(mime).isFormatSupported(format)) candidates.add(codec);
            } catch (IllegalArgumentException ignored) {
                // This codec does not advertise the requested MIME type.
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            candidates.sort((a, b) -> Boolean.compare(b.isHardwareAccelerated(), a.isHardwareAccelerated()));
        }
        IOException failure = new IOException("No platform decoder for " + mime);
        for (MediaCodecInfo codec : candidates) {
            try {
                return MediaCodec.createByCodecName(codec.getName());
            } catch (IOException | RuntimeException e) {
                failure.addSuppressed(e);
            }
        }
        throw failure;
    }
}
