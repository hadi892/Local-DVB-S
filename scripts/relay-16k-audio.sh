#!/usr/bin/env bash
set -euo pipefail

# Usage:
#   ./scripts/relay-16k-audio.sh INPUT_MPEGTS srt://TABLET_IP:9000?mode=caller
#
# INPUT_MPEGTS must be a real, authorized MPEG-TS source containing audio.
# This script sends audio only. It does not tune satellites or create RF/IQ.
# 8 kbit/s AAC is the elementary-stream target; total wire rate is NOT capped.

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
  -map 0:a:0 -vn \
  -c:a aac -profile:a aac_low \
  -b:a 8k -maxrate 8k -bufsize 16k \
  -ac 1 -ar 16000 \
  -mpegts_flags +resend_headers \
  -flush_packets 1 \
  -f mpegts "$OUTPUT"
