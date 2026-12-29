#!/bin/bash
# Full build (about 2 h on 4 cores). Usage: ./build.sh <work dir> <python with: bpy numpy scipy scikit-image opencv-python-headless>
# Re-running resumes from the frames already rendered.
set -e; cd "$(dirname "$0")"; T=$1; PY=${2:-python3}
"$PY" film.py "$T/frames" 540 960 6 0:480
"$PY" grade.py "$T/frames" "$T/graded"
"$PY" ../mashiach-video/music.py "$T/m.wav"
ffmpeg -loglevel error -y -framerate 24 -i "$T/graded/f%04d.jpg" -i "$T/m.wav" -vf "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p" \
 -c:v libx264 -crf 17 -maxrate 10M -bufsize 20M -preset slow -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv \
 -c:a aac -b:a 192k -movflags +faststart mashiach-3d.mp4
