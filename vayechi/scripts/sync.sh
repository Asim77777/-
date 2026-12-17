#!/bin/bash
# After data/orig.srt and data/project.json exist: prompted re-passes, tempo grid, word alignment, waveform.
set -e
cd "$(dirname "$0")/.."
python3 -I scripts/transcribe_extra.py
python3 -I scripts/grid.py
python3 -I scripts/align.py
python3 -I scripts/waveform.py
