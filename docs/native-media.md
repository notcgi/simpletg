# Native media stack

## Sending video

Compatible MP4 (H.264/HEVC, AAC or no audio) is sent unchanged. Other video
containers/codecs supported by Android's extractor and decoder use the existing
`MediaCodecVideoConvertor` to produce MP4. H.264/AAC can be remuxed; other tracks
are encoded through the platform pipeline. Automatic encoding is capped at a
1920-pixel long edge and 60 fps. Explicit “send as file” still sends a document.
If Android cannot extract/decode the source, it remains a document: retaining a
native playback decoder does not provide a native fallback transcoder.

The ordinary video editor in PhotoViewer has no trim timeline, manual quality
picker, effects/crop/paint controls or preview conversion jobs. Playback seeking
is retained. Photo editing and shared camera, round-message, avatar and sticker
components remain; they must not be deleted as video-only code. Stories are
disabled by the existing BuildVars setting, but their shared source is retained.

## Dependency map

| Dependency | Remaining callers and purpose | Decision |
| --- | --- | --- |
| avcodec | `gifvideo.cpp` animations; WebRTC software H.264 decoder | Retained with video decoders only. Ordinary playback uses Media3/MediaCodec. |
| avformat | Native animation demuxing and WebM sticker output | Retained with MOV/GIF/Matroska demuxers. Metadata now uses MediaExtractor/MediaMetadataRetriever. |
| avutil | Shared support for the remaining native video paths | Retained. |
| swscale | Native animation pixel conversion into ImageReceiver bitmaps | Retained; this renderer has not been migrated to Surface. |
| swresample | Former Media3 FFmpeg audio extension | Removed from CMake, prebuilt archives and FFmpeg build. |
| libvpx | WebRTC VP8/VP9 and WebM stickers, including alpha | Retained; opaque Surface output cannot replace alpha rendering. |
| dav1d | AV1 in the remaining native animation path | Retained for compatibility. Ordinary video playback selects Android codecs. |
| OpenH264 | WebRTC software fallback | Retained to preserve calls. |
| libyuv | WebRTC/camera buffers and native image conversion | Retained; removing it would break shared paths. |
| Opus/Ogg/Opusfile | Voice recording, Telegram Ogg framing, waveform and native voice operations | Retained pending end-to-end compatibility validation of a system recorder. Playback uses Media3 platform audio decoding. |
| tlottie | TGS animated stickers and emoji | Retained; ImageDecoder does not decode TGS. |

The Media3 FFmpeg extension dependency and JNI translation unit are removed.
FFmpeg AAC, ALAC, FLAC, MP3 and libopus decoders and audio-only demuxers/parsers
are disabled in the rebuilt ARM64 archives. The old FFmpeg metadata and audio
waveform JNI methods are removed. Shared timeline audio waveform generation now
uses MediaExtractor/MediaCodec and handles PCM16/float output and cancellation.
No remaining native submodule can be removed wholesale without removing a
retained capability. MTProto, tgnet and cryptography are unchanged.

## Playback and animation

Media3 remains the video/streaming player. Hardware decoders are preferred with
platform fallback enabled. Conversion decoder selection checks codec format
capabilities (including advertised profile/level/size) and prioritizes hardware.
Decoder output continues through the existing Surface pipeline.

Actual GIF87a/GIF89a files use ImageDecoder/AnimatedImageDrawable on API 28+.
MP4, WebM and TGS are not treated as GIF. Native fallback is retained for older
Android, failed framework GIF decoding and specialized animation consumers.
Each animation renderer limits concurrent animation to eight instances and
pauses when it is no longer drawn. This is a per-renderer limit, not a single
combined budget across GIF, native video and Lottie. Offscreen native decoder
buffers follow the existing receiver lifetime and cache policy.

## Build and audit

Only arm64-v8a is packaged; other architecture archives/headers are removed.
Gradle build caching is enabled. Full LTO remains enabled for release and is
disabled for CMake Debug compilation. Prebuilt archives are shared between
build types.

```sh
./Tools/build-local.sh
python3 Tools/check-native-media.py \
  --apk TMessagesProj_App/build/outputs/apk/afat/release/app.apk \
  --elf TMessagesProj/build/intermediates/merged_native_libs/release/mergeReleaseNativeLibs/out/lib/arm64-v8a/libtmessages.49.so \
  --nm "$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/darwin-x86_64/bin/llvm-nm"
```

Use the unstripped ELF from the same build. The audit checks APK architectures,
removed symbols and retained voice/video symbols; it does not claim that all
FFmpeg code is absent. Native archives can be regenerated with the existing
`jni/prebuild` scripts using the configured NDK, make and pkg-config.

## Validation and limits

Staged Java/native compilation and release assembly passed. The native symbol
audit passed. Device probes on Pixel 10a / Android 17 confirmed platform hardware
AVC/HEVC/VP8/VP9/AV1 codecs and platform Opus support. Production metadata and
decoder-selection code was exercised on repository MP4 and MKV fixtures:
MP4 was eligible for unchanged sending, MKV required conversion, and both
selected `c2.exynos.h264.decoder`.

These probes do not establish end-to-end conversion, audio/video sync, Telegram
upload, GIF rendering, calls or voice recording correctness. Those app-level
flows still need a functional smoke test on the assembled APK. No performance,
battery or before/after size measurements were performed, as requested.
