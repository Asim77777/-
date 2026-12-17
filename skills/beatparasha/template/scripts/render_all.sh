#!/bin/bash
# Render the chosen fusion themes in parallel chunks, then concat and mux the original audio.
set -e
cd "$(dirname "$0")/.."
OUT=${OUT:-out}; mkdir -p $OUT/chunks
DUR=$(python3 -c "import json;print(json.load(open('engine/timing.json'))['duration'])")
N=${N:-$(python3 -c "import math;print(math.ceil($DUR*30))")}; C=4; STEP=$(( (N + C - 1) / C ))
THEMES=${THEMES:-"fusionplus"}
jobs=""
for th in $THEMES; do for i in $(seq 0 $((C-1))); do a=$((i*STEP)); b=$(( (i+1)*STEP < N ? (i+1)*STEP : N )); echo "$th $i $a $b"; done; done |
  xargs -P 4 -L 1 bash -c 'node scripts/render.js video $0 '"$OUT"'/chunks/$0_$1.mp4 $2 $3 > '"$OUT"'/chunks/$0_$1.log 2>&1'
declare -A NAME=([fusion]=clip [fusion3d]=clip-3d [fusionplus]=clip-plus [bold]=vayechi-1-bold [collage]=vayechi-2-collage [explosive]=vayechi-3-explosive [sunset3d]=vayechi-4-sunset3d [minimal]=vayechi-5-minimal [fusion12]=vayechi-6-fusion)
for th in $THEMES; do
  ls $OUT/chunks/${th}_*.mp4 | sort -t_ -k2 -n | sed "s#^#file '$PWD/#;s#\$#'#" > $OUT/chunks/$th.txt
  ffmpeg -v error -y -f concat -safe 0 -i $OUT/chunks/$th.txt -i data/song.m4a -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -shortest -movflags +faststart $OUT/${NAME[$th]}.mp4
  echo "done $th"
done
