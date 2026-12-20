#!/usr/bin/env bash
set -euo pipefail

# Run on a permitted upstream relay host, NOT on the Android tablet.
# Usage:
#   ./scripts/relay-16k-av.sh INPUT_MPEGTS SRT_DESTINATION
#
# INPUT_MPEGTS must be a real, authorized MPEG-TS source with video and audio.
# This script does not tune satellite RF or create a live source.
# Elementary-stream targets: 4 kb/s H.264 + 8 kb/s AAC.
# The complete network wire rate is NOT hard-capped at 16 kb/s.

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 INPUT_MPEGTS SRT_DESTINATION" >&2
  exit 2
fi

INPUT="$1"
OUTPUT="$2"

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg is required on the upstream relay host." >&2
  exit 127
fi

exec ffmpeg \
  -hide_banner -nostdin -loglevel warning \
  -i "$INPUT" \
  -map 0:v:0 -map 0:a:0 \
  -vf "scale=96:54:force_original_aspect_ratio=decrease,pad=96:54:(ow-iw)/2:(oh-ih)/2,fps=1" \
  -c:v libx264 -preset veryfast -tune zerolatency \
  -profile:v baseline -pix_fmt yuv420p \
  -b:v 4k -maxrate:v 4k -bufsize:v 8k \
  -g 10 -keyint_min 10 -sc_threshold 0 -bf 0 \
  -c:a aac -profile:a aac_low \
  -b:a 8k -ac 1 -ar 12000 \
  -muxdelay 0 -muxpreload 0 \
  -mpegts_flags +resend_headers \
  -flush_packets 1 \
  -f mpegts "$OUTPUT"
