---
name: beatparasha
description: Builds a 1080p kinetic-typography lyric video (קליפ מילים) for a Hebrew song on the weekly Torah portion, with every word on its beat. It uses the "fusion-plus" look approved for "עוד אבינו חי" (פרשת ויגש). The look combines a player-card intro, a tilted lyric sheet, a 3D chorus stage with a particle hook, a letter ring and a waveform interlude. It adds story line-art per verse, particle figures for embrace lines and glowing key words. Bible quotes get ״ ״ and words get niqqud. Use whenever the user sends a song (m4a/mp3/wav) plus lyrics (PDF/text/SRT) and asks for a clip, lyric video, subtitles video, קליפ, כתוביות, סרטון מילים or "כמו הקליפ של ויגש". Also use when they name beatparasha, or want the same clip remade for a new song, an updated mix or another parasha.
---

# beatparasha: a beat-synced lyric clip for a parasha song

`template/` holds a complete, deterministic pipeline. It turns audio and lyrics into word timings on a variable-tempo beat grid, then renders them with a three.js engine in headless Chromium and muxes the result with ffmpeg. Each frame is a pure function of `t`, so it renders in parallel chunks.

To make a clip for a new song, you do four things:
1. Copy the template.
2. Feed it the song.
3. Write one `data/project.json` describing the song.
4. Check the stills, then render.

The user speaks Hebrew. Reply in Hebrew.

## 1. Set up the project
```bash
cp -r ~/.claude/skills/beatparasha/template <work>/clip && cd <work>/clip
npm install                     # three@0.170 (engine/vendor already has the module; this is for parity)
pip install faster-whisper librosa soundfile pillow   # if missing
scripts/prepare.sh /path/to/song.m4a [/path/to/lyrics.srt]
```
`prepare.sh` writes these files:
- `data/song.m4a`
- `song.wav` (22.05 kHz) and `song16.wav` (16 kHz)
- `whisper_words.json`, from faster-whisper large-v3 on CPU, which takes about 10 minutes
- `beats.json`

**Timed lyrics (`data/orig.srt`).** Songs exported from Suno and similar tools often embed a mov_text SRT, and `prepare.sh` extracts it. Its blocks look like `[Verse 1]`, `[Chorus]`, `[Post-Chorus]`, `[Outro]` (zero-length header blocks), followed by the lines.

If there is no SRT, build one in that format:
- Take the line texts from the lyrics.
- Time each line from `data/whisper_words.json`. A window of about ±1 s is enough, because alignment searches ±4 s around it.
- Use the user's lyrics, with their niqqud, as the source of truth for the text.

Section names drive the scenes:
| Section name | Scene |
|---|---|
| contains `Chorus` (but not `Post`) | stage scene |
| `Post-Chorus` or `Outro` | ring scene |
| anything else | verse sheet |
| a gap longer than 4 s between sections | waveform interlude |

## 2. Write `data/project.json`
Start from `data/project.example.json`, the approved ויגש config. The fields:
- **`title`**: the song name, with niqqud.
- **`parasha`**: for example "פָּרָשַׁת וַיִּגַּשׁ". The opening card reads "parasha – title". The user asked for this exact pattern, fully vocalised.
- **`cover`**: two short lines for the cover art.
- **`hook`**: the chorus phrase that is built out of particles, written as it appears in the lyrics.
- **`ringWord`**: the word tiled inside the rotating circle, usually the post-chorus refrain word.
- **`keyWords`**: 4 to 6 emotionally central words. Each one gets a wipe-in, a pop, a short glow and an underline the length of one beat. Keep the list short, or nothing stands out.
- **`embraceWords`**: words that mark the lines where the particle figures (two people embracing) should appear. Leave it empty if the song has no such moment.
- **`motifs`**: maps a section name to a motif from the library: `pyramids`, `sackCup`, `columns`, `tearSprout`, `wagons`, `wellStars`, `road`, `wheat`.
  - Pick a motif for what each verse narrates.
  - If the parasha needs a new image, add it to `MOTIFS` in `engine/fusion.js`. Examples: sea waves, a ladder, a burning bush, tablets, a tent.
  - Write a new motif as a function that returns polylines in 2048×1152 canvas space. Use the helpers `arcP`, `bezP`, `horizon`, `star`, `wheel`, `column`, `sprout`, `wheat`.
  - Keep motifs in the side and bottom bands (x<550 or x>1500, y>550), because the text sits in the centre.
- **`niqqudFix`**: maps a bare word to its vocalised form. Scan the lyrics for words without niqqud and fill them in, since the user wants every word vocalised.
- **`quotes`**: entries of the form `[text the line contains, exact verse wording, source]`. These words get ״ ״, and an underline on screen.
  - Quote only phrases that match the pasuk's wording exactly. Paraphrases like "יוסף עוד חי" (the pasuk reads "עוד יוסף חי") stay unquoted.
  - Verify every pasuk on sefaria.org.il (the torah-hebrew-sources skill) before adding it. Never quote from memory. If Sefaria can't be reached, say so and leave that quote out.
- **`extraPasses`**: `{start, end, prompt}` windows where Whisper missed or hallucinated, with the real lyrics as the prompt. Whisper often skips the first verse over a soft intro, or invents "תודה" / "אהלן".
  - Inside these windows, the re-pass words replace the first pass.
  - Make sure a window does not swallow the first words of the next section.
- **`whisperCutoff`**: leave it null, and it defaults to the last line's end + 10 s. Set it if Whisper hallucinates in the outro.

## 3. Sync
```bash
scripts/sync.sh      # prompted re-passes → tempo grid → alignment → waveform
```
`align.py` prints `matched N/M lyric words`.
- Above about 95% is good. The ויגש songs got 247/260 and 251/260.
- If it is lower, check which lines it missed against the transcription log. Add an `extraPasses` window for them and rerun.

The script also writes `out/lyrics-quoted.srt`, which is the deliverable SRT.

## 4. Look before rendering
```bash
node scripts/render.js stills fusionplus out/st <t1> <t2> ...
```
Pick these times from the printed section cuts:
- the intro (~8 s)
- a few seconds into each verse (to check the motif)
- an embrace line
- the chorus hook
- the ring
- an interlude
- the outro (duration − 3)

Tile the stills with ffmpeg `hstack`/`vstack` and look at them. Check:
- RTL order is right and niqqud isn't clipped.
- ״ ״ sit around the quoted phrases.
- The ring circle sits above the sung line without covering it. That was a user complaint, and it is fixed in the template.
- Interludes show only the waveform, the time and the small track caption, with no section labels. The user asked to remove them.
- The motifs don't cover the text.

Then run the palette check:
```bash
python3 -I scripts/palette_check.py out/st/*.jpg    # want p99 < 13
```
The palette is exactly six colours: #213A58 #0C6478 #15919B #09D1C7 #46DFB1 #80EE98. Every colour on screen must be a mix of these, with no white or black. The user asked for this explicitly and also asked that it not look like "AI slop". Keep new elements thin, few and motivated by the music.

## 5. Render and deliver
```bash
THEMES="fusionplus" bash scripts/render_all.sh      # → out/clip-plus.mp4  (~15 min, 4 parallel chunks)
ffprobe -v error -show_entries format=duration -of csv=p=0 out/clip-plus.mp4
```
The themes are:
| Theme | Output | Look |
|---|---|---|
| `fusionplus` | `out/clip-plus.mp4` | the approved final look |
| `fusion` | `out/clip.mp4` | the same without line art, figures or key-word effects |
| `fusion3d` | `out/clip-3d.mp4` | extruded 3D subtitles, about 2.5× slower |

Pass several themes separated by spaces to render several versions.

- The output duration should equal the song's duration.
- Send the MP4s and `out/lyrics-quoted.srt` to the user.
- In Hebrew, summarise the scenes, the quotes (with sources), the niqqud fixes and the match rate.
- Say that sync was checked numerically and visually, not by listening.

## Engine map (`engine/fusion.js`)
Read this when a change is requested.
- `scenes`: built from the sections. Cuts land on the strongest beat just before the first sung word.
- **Hardcoded intro/outro timing:** the intro card opens at beat ≈2.45 s and dives into the cover 1.72 s before verse 1. The outro card closes at duration − 8.5 s.
- **Verse:**
  - `drawVerseSheet` draws prev, current and next lines on a curved sheet.
  - `drawLyricLine` handles per-word states and the key-word effect.
- **Motifs and figures:** `drawMotif` and `drawFigures`. They are active only when `PLUS`.
- **Chorus:**
  - `drawChorus` draws the caption and the slammed headline chunk.
  - `particleTargets` builds the hook from particles.
- **Ring:** `drawRing` draws the circle (centre H/2−150, radius 240). The sung line sits on the sheet at y −2.35.
- **Interlude:** `drawTimeline(…, false)` shows the waveform with no labels.
- **Player card:** `drawCard`.
- **Post shader:** a vertical stretch blur, plus an iris ring at each cut.
- **Chromium flags:** `--use-angle=swiftshader --enable-unsafe-swiftshader`. They are already in `render.js`.

## Alternative look: the "sunset" engine (5 themes)
`engine/sunset.js` + `sunset.html` is a Canvas2D engine made for "שִׁבְטֵי יָהּ" (פרשת ויחי). It mixes three motion languages: Big Titles (giant stacked words, offset shadows, echoes, split panels, word wall), Gravel Pit (torn paper labels, grain, rotated tags) and Explosive text (slam-in, palette split, debris, stacked lines, shake). Themes: `bold`, `collage`, `explosive`, `sunset3d`, `minimal`.
- Render: `THEMES="bold collage explosive sunset3d minimal" scripts/render_all.sh`.
- The palette is hard-coded in `PAL` in sunset.js. Put the same swatches in `project.json` → `palette` so that `palette_check.py` tests against them.
- `keyWords`: the first 12 are used as the tribe wall (intro, interludes, outro) and as the giant background word in verses.
- align.py also corrects word starts that Whisper placed too early (the SRT line start, short words, long words → the strongest onset) and spreads out merged words.
- Theme `fusion12` (the approved "Bold × Collage" mix), version 2. The user rejected the tribe illustrations: don't draw pictures for the tribes. Also don't use print marks (corner circles, a palette swatch strip).
  - A torn cream half-panel switches side for each tribe; the line's words sit inside it.
  - On the blue half, the tribe's name, huge. It is assembled from paper scraps that fly in, revealed with a wipe and drawn with echoes. Its size is capped at 43% of the width so it is never cut off.
  - A live 2.5D camera: `cam`/`layer` with depth per layer, slow breathing, a punch on strong beats, and a push in on each cut.
  - Key words are stamped in ink (`stamp`): lifted, slammed down, ink bleeding into the paper, splatter and wear marks, and a stamp frame around tribe names.
  - In the chorus, a torn sheet between two marquee strips of the 12 names.
  - In the opening, interludes and ending, a typographic wall of 12 name labels, each stamped on its beat.
  - Lines whose subject is a tribe should open with the tribe's name (as with "וְיִשָּׂשכָר").

### Shorts (vertical 1080×1920)
- `bash scripts/render_short.sh <theme> <start_s> <end_s> <name>`: renders `?portrait=1` (env `PORTRAIT=1` in render.js), with engine time equal to song time so everything stays on the beat. It cuts the audio with `-ss`, and fades in and out to the palette's blue.
- Portrait mode, currently in `fusion12` only:
  - the half-panel goes top or bottom, with the giant name in the other half (`verse12v`);
  - the title stacks the `cover` words;
  - the wall is 3×4;
  - in the chorus, a tall sheet with marquees at 11.5% and 88.5%, and only the current line (the previous one fades out).
- Choosing a segment:
  - Start the short at a section's cut (`T.sections[].cut` minus 0.02). The hook comes in under a second and the previous section doesn't show.
  - End it at the outro (title plus fade), or about 1s after the end of a chorus.
  - Keep it under 60s.
  - In Vayechi: "הַמַּלְאָךְ הַגֹּאֵל" ran 191.55→226.4; the opening "שִׁבְטֵי יָהּ" plus Reuven, Shimon and Levi plus the chorus ran 5.0→56.3.
