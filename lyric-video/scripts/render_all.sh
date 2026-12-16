#!/bin/bash
# Render all 5 themes in parallel chunks, then concat and mux the original audio.
set -e
cd "$(dirname "$0")/.."
OUT=${OUT:-out}; mkdir -p $OUT/chunks
N=${N:-7745}; C=4; STEP=$(( (N + C - 1) / C ))
THEMES=${THEMES:-"gold mono scroll neon dawn"}
jobs=""
for th in $THEMES; do for i in $(seq 0 $((C-1))); do a=$((i*STEP)); b=$(( (i+1)*STEP < N ? (i+1)*STEP : N )); echo "$th $i $a $b"; done; done |
  xargs -P 4 -L 1 bash -c 'node scripts/render.js video $0 '"$OUT"'/chunks/$0_$1.mp4 $2 $3 > '"$OUT"'/chunks/$0_$1.log 2>&1'
declare -A NAME=([fusion]=7-fusion [fusion3d]=8-fusion-3d [fusionplus]=7-fusion-plus [gold]=1-gold-egypt [mono]=2-minimal-bw [scroll]=3-scroll-parchment [neon]=4-neon-glitch [dawn]=5-light-from-darkness)
for th in $THEMES; do
  ls $OUT/chunks/${th}_*.mp4 | sort -t_ -k2 -n | sed "s#^#file '$PWD/#;s#\$#'#" > $OUT/chunks/$th.txt
  ffmpeg -v error -y -f concat -safe 0 -i $OUT/chunks/$th.txt -i data/song.m4a -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -shortest -movflags +faststart ../clips/variation-${NAME[$th]}.mp4
  echo "done $th"
done
