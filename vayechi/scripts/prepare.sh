#!/bin/bash
# Usage: scripts/prepare.sh <song.m4a|mp3|wav> [lyrics.srt]
# Decodes the song, transcribes it, finds the beat grid. Run sync.sh after writing data/project.json.
set -e
cd "$(dirname "$0")/.."
mkdir -p data out
ffmpeg -v error -y -i "$1" -vn -c:a aac -b:a 256k data/song.m4a
if [ -n "$2" ]; then cp "$2" data/orig.srt
elif ffmpeg -v error -y -i "$1" -map 0:s:0 data/orig.srt 2>/dev/null; then echo "embedded SRT extracted"
else echo "NO SRT: build data/orig.srt from the lyrics + data/whisper_words.json (see SKILL.md)"; fi
ffmpeg -v error -y -i data/song.m4a -ac 1 -ar 22050 data/song.wav
ffmpeg -v error -y -i data/song.m4a -ac 1 -ar 16000 data/song16.wav
python3 -I scripts/transcribe.py data/song16.wav data/whisper_words.json large-v3
python3 -I scripts/beats.py data/song.wav data/beats.json
