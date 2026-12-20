#!/usr/bin/env bash
set -euo pipefail

# Usage:
#   ./scripts/relay-128k.sh INPUT_MPEGTS srt://TABLET_IP:9000?mode=caller
#
# INPUT_MPEGTS must be a real, authorized MPEG-TS source from a DVB-S/S2
# receiver/decoder. This script does not tune Ku-band or create RF/IQ.
#
# The elementary streams target 80 kb/s video + 24 kb/s audio. The remaining
# headroom is for MPEG-TS/SRT/IP overhead. Actual wire rate must be measured.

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
  -map 0:v:0? -map 0:a:0? \
  -vf "scale=160:90:force_original_aspect_ratio=decrease,pad=160:90:(ow-iw)/2:(oh-ih)/2,fps=10" \
  -c:v libx264 -preset veryfast -tune zerolatency \
  -profile:v baseline -pix_fmt yuv420p \
  -b:v 80k -maxrate 80k -bufsize 160k \
  -g 20 -keyint_min 20 -sc_threshold 0 \
  -c:a aac -b:a 24k -ac 1 -ar 24000 \
  -mpegts_flags +resend_headers \
  -f mpegts "$OUTPUT"
