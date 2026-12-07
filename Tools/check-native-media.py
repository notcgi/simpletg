#!/usr/bin/env python3
"""Audit an APK and its matching unstripped native library after a release build."""
import argparse
import re
import subprocess
import zipfile
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--elf", type=Path, required=True, help="Matching unstripped libtmessages.49.so")
    parser.add_argument("--nm", required=True, help="NDK llvm-nm executable")
    args = parser.parse_args()
    with zipfile.ZipFile(args.apk) as apk:
        libraries = [name for name in apk.namelist() if name.startswith("lib/") and name.endswith(".so")]
    if not libraries or {name.split("/")[1] for name in libraries} != {"arm64-v8a"}:
        raise SystemExit("FAIL: APK must contain ARM64 native libraries only")
    symbols = subprocess.check_output([args.nm, "--defined-only", str(args.elf)], text=True)
    forbidden = [
        r"\bswr_\w+", r"Java_androidx_media3_decoder_ffmpeg\w*",
        r"\w*FfmpegAudioWaveformLoader\w*", r"\w*nGetVideoInfo\w*",
        r"\bff_(?:aac|aac_fixed|mp3|mp3float|flac|alac|libopus)_decoder\b",
    ]
    for pattern in forbidden:
        match = re.search(pattern, symbols)
        if match:
            raise SystemExit(f"FAIL: removed media symbol remains: {match.group()}")
    # Prevent a stripped/empty symbol table from producing a false success and
    # confirm that the voice-recording JNI and specialized decoders remain.
    required = [
        "Java_org_telegram_messenger_MediaController_startRecord",
        "Java_org_telegram_messenger_MediaController_writeFrame",
        "Java_org_telegram_messenger_MediaController_getWaveform",
        "ff_h264_decoder", "ff_libvpx_vp9_decoder", "ff_libdav1d_decoder",
    ]
    for symbol in required:
        if not re.search(r"\b" + re.escape(symbol) + r"\b", symbols):
            raise SystemExit(f"FAIL: expected retained symbol missing: {symbol}")
    print("PASS: ARM64-only APK; removed JNI/audio decoder/resampler symbols absent; retained voice and video symbols present")


if __name__ == "__main__":
    main()
