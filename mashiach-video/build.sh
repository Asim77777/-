#!/bin/bash
# Builds mashiach.mp4 (needs node+playwright, python3+numpy, ffmpeg). Usage: ./build.sh <temp dir>
set -e; cd "$(dirname "$0")"; T=${1:-$(mktemp -d)}
python3 music.py "$T/m.wav" & node render.mjs video "$T/v" & wait
ffmpeg -loglevel error -y -framerate 30 -i "$T/v/f%04d.jpg" -i "$T/m.wav" -vf "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p" \
 -c:v libx264 -crf 20 -maxrate 7M -bufsize 14M -preset medium -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv \
 -c:a aac -b:a 192k -movflags +faststart mashiach.mp4
