#!/bin/bash
# Render a vertical 1080x1920 short of the song between two times.
#   bash scripts/render_short.sh <theme> <start_s> <end_s> <out_name>
# Engine time = song time, so every scene, stamp and camera move stays on the beat.
# Fades: 0.3s in from blue, 0.7s out to blue (video); 0.25s in, 1.2s out (audio).
set -e
cd "$(dirname "$0")/.."
TH=$1; A=$2; B=$3; NAME=$4; OUT=${OUT:-out}; C=4
mkdir -p $OUT/chunks
F0=$(python3 -c "print(round($A*30))"); F1=$(python3 -c "print(round($B*30))"); STEP=$(( (F1 - F0 + C - 1) / C ))
for i in $(seq 0 $((C-1))); do a=$((F0+i*STEP)); b=$(( F0+(i+1)*STEP < F1 ? F0+(i+1)*STEP : F1 )); echo "$i $a $b"; done |
  PORTRAIT=1 xargs -P $C -L 1 bash -c 'node scripts/render.js video '"$TH"' '"$OUT"'/chunks/short_'"$NAME"'_$0.mp4 $1 $2 > '"$OUT"'/chunks/short_'"$NAME"'_$0.log 2>&1'
ls $OUT/chunks/short_${NAME}_*.mp4 | sort -t_ -k3 -n | sed "s#^#file '$PWD/#;s#\$#'#" > $OUT/chunks/short_$NAME.txt
D=$(python3 -c "print($B-$A)")
ffmpeg -v error -y -f concat -safe 0 -i $OUT/chunks/short_$NAME.txt -ss $A -t $D -i data/song.m4a \
  -filter_complex "[0:v]fade=t=in:st=0:d=0.3:color=0x8A99B1,fade=t=out:st=$(python3 -c "print($D-0.7)"):d=0.7:color=0x8A99B1[v];[1:a]afade=t=in:st=0:d=0.25,afade=t=out:st=$(python3 -c "print($D-1.2)"):d=1.2[a]" \
  -map "[v]" -map "[a]" -c:v libx264 -preset medium -crf 17 -pix_fmt yuv420p -c:a aac -b:a 256k -movflags +faststart $OUT/$NAME.mp4
echo "done $NAME"
