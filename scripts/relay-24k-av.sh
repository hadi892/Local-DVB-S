#!/usr/bin/env bash
set -euo pipefail

# Usage:
#   ./scripts/relay-24k-av.sh INPUT_MPEGTS srt://TABLET_IP:9000?mode=caller
#
# INPUT_MPEGTS must be a real, authorized MPEG-TS source with video and audio.
# This script re-encodes both streams at very low rates; it does not tune RF.
# Elementary-stream targets are 10 kb/s video + 10 kb/s audio.
# The complete network wire rate is NOT hard-capped at 24 kb/s.

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 INPUT_MPEGTS SRT_DESTINATION" >&2
  exit 2
fi

INPUT="$1"
OUTPUT="$2"

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg is required on the remote relay host." >&2
  exit 127
fi

exec ffmpeg \
  -hide_banner -nostdin -loglevel warning \
  -i "$INPUT" \
  -map 0:v:0 -map 0:a:0 \
  -vf "scale=160:90:force_original_aspect_ratio=decrease,pad=160:90:(ow-iw)/2:(oh-ih)/2,fps=2" \
  -c:v libx264 -preset veryfast -tune zerolatency \
  -profile:v baseline -pix_fmt yuv420p \
  -b:v 10k -maxrate:v 10k -bufsize:v 20k \
  -g 10 -keyint_min 10 -sc_threshold 0 -bf 0 \
  -c:a aac -profile:a aac_low \
  -b:a 10k -ac 1 -ar 16000 \
  -muxdelay 0 -muxpreload 0 \
  -mpegts_flags +resend_headers \
  -flush_packets 1 \
  -f mpegts "$OUTPUT"
