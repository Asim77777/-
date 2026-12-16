# קליפ מילים – "וַיִּגַּשׁ" (5 וריאציות)

צינור עבודה דטרמיניסטי ליצירת קליפ kinetic typography מסונכרן לביט.

| שלב | קובץ | מה הוא עושה |
|---|---|---|
| 1 | `scripts/transcribe.py` | faster-whisper large-v3 – חותמות זמן לכל מילה |
| 2 | `scripts/beats.py`, `scripts/grid.py` | אנרגיה/onsets, ורשת ביט עם טמפו משתנה (127→131.7 BPM) |
| 3 | `scripts/align.py` | יישור מילות השיר (מנוקדות) לזמני Whisper, הצמדה ל־onset ווקאלי, קאטים על ביט, סימון ציטוטי פסוק |
| 4 | `engine/` | מנוע Canvas ‏`renderFrame(t)` – 5 ערכות: `gold`, `mono`, `scroll`, `neon`, `dawn` |
| 5 | `scripts/render.js`, `scripts/render_all.sh` | Playwright → ffmpeg ‏(1080p30, H.264 + אודיו מקורי) |

תצוגה מקדימה: לפתוח את `engine/index.html?theme=gold&t=49` בדפדפן.

ציטוטי פסוק (מאומתים מול ספריא): ״וְהַנַּעַר אֵינֶנּוּ״ (בראשית מד, לד), ״אֲנִי יוֹסֵף״ (מה, ג),
״אַל תֵּעָצְבוּ״ ו״לְמִחְיָה שְׁלָחַנִי אֱלֹקִים לִפְנֵיכֶם״ (מה, ה), ״רַב, עוֹד יוֹסֵף בְּנִי חָי״ (מה, כח), ״אַל תִּירָא״ (מו, ג).

## גרסה 6 – fusion
`engine/fusion.html` + `engine/fusion.js` (three.js, WebGL). שילוב של 4 רפרנסים: כרטיס נגן ודף מילים מוטה (tsnvisual),
במה תלת־ממדית עם זרקור וכותרת מחלקיקים (whizz), ציר waveform וכתמי mesh (Eleven Music), טבעת אותיות ומעברי מתיחה/iris (RYSE).
פלטה: ‎#213A58 #0C6478 #15919B #09D1C7 #46DFB1 #80EE98 בלבד (`scripts/palette_check.py` בודק פריימים).
רינדור: `THEMES=fusion OUT=out/fusion scripts/render_all.sh`.
