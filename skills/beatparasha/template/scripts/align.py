# Build timing.json: lyric words (with niqqud + Bible-quote flags) aligned to Whisper word
# times, snapped to vocal onsets; sections with beat-snapped cut points; beats/energy.
import json, re, os, unicodedata, difflib, numpy as np, librosa
CFG = json.load(open('data/project.json', encoding='utf-8'))

NIQQUD = re.compile(r'[֑-ׇ]')
def bare(s): return re.sub(r'[^א-ת]', '', NIQQUD.sub('', s))

# ---------- 1. lyrics from the SRT embedded in the m4a ----------
# words that came without niqqud in the source lyrics
NIQQUD_FIX = CFG.get('niqqudFix', {})
srt = open('data/orig.srt', encoding='utf-8').read().strip().split('\n\n')
def ts(x):
    h, m, s = x.replace(',', '.').split(':'); return int(h)*3600 + int(m)*60 + float(s)
sections, lines = [], []
for blk in srt:
    parts = blk.strip().split('\n')
    a, b = [ts(x.strip()) for x in parts[1].split('-->')]
    text = ' '.join(parts[2:]).strip()
    if text.startswith('['):
        sections.append({'name': text.strip('[]'), 'srt': a, 'lines': []}); continue
    text = text.replace('״', '').replace('"', '')
    for src_w, fixed_w in NIQQUD_FIX.items(): text = text.replace(src_w, fixed_w)
    li = {'text': text, 'srt0': a, 'srt1': b, 'section': len(sections)-1}
    sections[-1]['lines'].append(len(lines)); lines.append(li)

# ---------- 2. Bible-quote spans (verified on sefaria.org.il) ----------
# (line text contains, quoted phrase, source)
QUOTES = [tuple(q) for q in CFG.get('quotes', [])]   # [line contains, exact verse wording, source]
words = []
for li_i, li in enumerate(lines):
    toks = li['text'].split()
    qflags = [None]*len(toks)
    for key, phrase, src in QUOTES:
        if key in li['text']:
            pw = phrase.split()
            for i in range(len(toks)-len(pw)+1):
                if [bare(t) for t in toks[i:i+len(pw)]] == [bare(p) for p in pw]:
                    for k in range(len(pw)): qflags[i+k] = src
    li['words'] = []
    for i, t in enumerate(toks):
        m = re.match(r'^(.*?)([,.!?;:]*)$', t)
        core, punct = m.group(1), m.group(2)
        q = qflags[i]
        qs = q is not None and (i == 0 or qflags[i-1] is None)
        qe = q is not None and (i == len(toks)-1 or qflags[i+1] is None)
        disp = ('״' if qs else '') + core + ('״' if qe else '') + punct
        w = {'text': disp, 'bare': bare(core), 'line': li_i, 'quote': q, 'qs': qs, 'qe': qe}
        li['words'].append(len(words)); words.append(w)

# ---------- 3. Whisper words ----------
W = json.load(open('data/whisper_words.json'))
# prompted re-transcriptions replace the first pass inside their windows
X = json.load(open('data/whisper_extra.json')) if os.path.exists('data/whisper_extra.json') else []
for ep in CFG.get('extraPasses', []):
    a0, a1 = ep['start'], ep['end']
    W = [w for w in W if not (a0 < w['s'] < a1)] + [w for w in X if a0 < w['s'] < a1]
cutoff = CFG.get('whisperCutoff') or (max(l['srt1'] for l in lines) + 10)
W = [w for w in W if w['s'] < cutoff]   # drops hallucinations in the instrumental tail
W.sort(key=lambda w: w['s'])
for w in W: w['bare'] = bare(w['w'])

def sim(a, b):
    if not a or not b: return 0.0
    return difflib.SequenceMatcher(None, a, b).ratio()

# Needleman-Wunsch with a time window per line (SRT +-4s)
n, m = len(words), len(W)
NEG = -1e9
D = np.full((n+1, m+1), NEG); D[0, :] = 0; D[:, 0] = np.arange(n+1)*-0.3
P = np.zeros((n+1, m+1), dtype=np.int8)
for i in range(1, n+1):
    li = lines[words[i-1]['line']]
    lo, hi = li['srt0']-4.0, li['srt1']+4.0
    for j in range(1, m+1):
        best, arg = D[i-1, j] - 0.3, 1          # skip lyric word
        if D[i, j-1] - 0.1 > best: best, arg = D[i, j-1] - 0.1, 2   # skip whisper word
        if lo <= W[j-1]['s'] <= hi:
            s = sim(words[i-1]['bare'], W[j-1]['bare'])
            v = D[i-1, j-1] + (s - 0.45)*2
            if v > best: best, arg = v, 3
        D[i, j], P[i, j] = best, arg
i, j = n, int(np.argmax(D[n]))
while i > 0 and j > 0:
    a = P[i, j]
    if a == 3:
        if sim(words[i-1]['bare'], W[j-1]['bare']) >= 0.4:
            words[i-1]['ws'], words[i-1]['we'] = W[j-1]['s'], W[j-1]['e']
        i, j = i-1, j-1
    elif a == 1: i -= 1
    else: j -= 1
matched = sum('ws' in w for w in words)
print(f'matched {matched}/{n} lyric words')

# ---------- 4. fill gaps, onset snap ----------
y, sr = librosa.load('data/song.wav', sr=22050); hop = 128
S = np.abs(librosa.stft(y, hop_length=hop)); fr = librosa.fft_frequencies(sr=sr)
voc = librosa.onset.onset_strength(S=librosa.amplitude_to_db(S[(fr > 250) & (fr < 3500)]), sr=sr, hop_length=hop)
von = librosa.onset.onset_detect(onset_envelope=voc, sr=sr, hop_length=hop, units='time', delta=0.04)

# whisper often starts a word at the previous word's end, absorbing the gap before it.
# first word of a line: trust the SRT line start when it falls inside the whisper word;
# any long word: move its start to the strongest vocal onset inside it.
von_t = np.array(von); von_s = voc[np.clip(librosa.time_to_frames(von_t, sr=sr, hop_length=hop), 0, len(voc)-1)] if len(von_t) else np.array([])
fixed = 0
for li in lines:
    k = li['words'][0]; w = words[k]
    if 'ws' in w and w['ws'] < li['srt0'] - 0.25 < li['srt0'] < w.get('we', w['ws']) - 0.04:
        w['ws'] = li['srt0']; fixed += 1
for w in words:
    if 'ws' in w and len(w['bare']) <= 3 and w.get('we', 0) - w['ws'] > 0.7:
        w['ws'] = w['we'] - 0.4; fixed += 1; continue   # a short word cannot take a whole second
    if 'ws' in w and w.get('we', 0) - w['ws'] > 0.8:
        m = (von_t > w['ws'] + 0.15) & (von_t < w['we'] - 0.2)
        if m.any() and von_s[m].max() > 1.5 * (von_s[(von_t >= w['ws'] - 0.1) & (von_t <= w['ws'] + 0.15)].max(initial=0) + 1e-6):
            w['ws'] = float(von_t[m][np.argmax(von_s[m])]); fixed += 1
print('late-start fixes', fixed)
for li in lines:
    ids = li['words']
    # anchors inside this line; else use the SRT window
    known = [k for k in ids if 'ws' in words[k]]
    if not known:
        t0, t1 = li['srt0'], li['srt1'] - 0.3
        L = [max(1, len(words[k]['bare'])) for k in ids]; c = np.cumsum([0]+L)/sum(L)
        for k, f in zip(ids, c[:-1]): words[k]['ws'] = t0 + f*(t1-t0)
        continue
    # interpolate missing words between anchors by letter count
    for idx, k in enumerate(ids):
        if 'ws' in words[k]: continue
        prev = next((ids[q] for q in range(idx-1, -1, -1) if 'ws' in words[ids[q]]), None)
        nxt = next((ids[q] for q in range(idx+1, len(ids)) if 'ws' in words[ids[q]]), None)
        if prev is not None and nxt is not None:
            a, b = words[prev].get('we', words[prev]['ws']+0.3), words[nxt]['ws']
            seg = ids[ids.index(prev)+1: ids.index(nxt)]
            pos = seg.index(k); words[k]['ws'] = a + (b-a)*pos/max(1, len(seg))
        elif prev is not None:
            words[k]['ws'] = words[prev].get('we', words[prev]['ws']+0.35) + 0.02
        else:
            words[k]['ws'] = max(li['srt0'], words[nxt]['ws'] - 0.35)
von = np.array(von)
snapped = 0
for w in words:
    t = w['ws']; c = von[(von > t-0.10) & (von < t+0.14)]
    if len(c): w['t'] = float(c[np.argmin(abs(c-t))]); snapped += 1
    else: w['t'] = float(t)
print('onset-snapped', snapped)
# monotonic, min spacing 70ms within line
for li in lines:
    ids = li['words']
    for a, b in zip(ids, ids[1:]):
        if words[b]['t'] < words[a]['t'] + 0.07: words[b]['t'] = words[a]['t'] + 0.07
# words squeezed together (whisper merged them into one token): share the span by letter count
for li_i, li in enumerate(lines):
    ids = li['words']
    for q in range(len(ids) - 1):
        a, b = words[ids[q]], words[ids[q+1]]
        if b['t'] - a['t'] < 0.12:
            nxt = words[ids[q+2]]['t'] if q + 2 < len(ids) else max(b.get('we', b['t'] + 0.5), b['t'] + 0.3)
            la, lb = max(1, len(a['bare'])), max(1, len(b['bare']))
            b['t'] = a['t'] + (nxt - a['t']) * la / (la + lb)
for li_i, li in enumerate(lines):
    li['t0'] = words[li['words'][0]]['t']
for li_i, li in enumerate(lines):
    lastw = words[li['words'][-1]]
    end_sung = lastw.get('we', lastw['t'] + 0.6)
    nxt = lines[li_i+1]['t0'] if li_i+1 < len(lines) else 1e9
    li['sungEnd'] = float(min(end_sung, nxt))
    li['t1'] = float(min(nxt, max(end_sung + 1.2, li['t0'] + 1.5)))

# ---------- 5. beats, accents, cuts ----------
B = json.load(open('data/beats.json'))
bt = np.array(B['beats'])
kick = librosa.onset.onset_strength(S=librosa.amplitude_to_db(S[fr < 120]), sr=sr, hop_length=hop)
ft = librosa.frames_to_time(np.arange(len(kick)), sr=sr, hop_length=hop)
acc = np.interp(bt, ft, kick); acc = np.clip(acc/np.percentile(acc, 95), 0, 1)
for s in sections:
    if not s['lines']: continue
    fw = lines[s['lines'][0]]['t0']
    cand = np.where((bt > fw-1.0) & (bt <= fw+0.06))[0]
    if len(cand):
        k = cand[np.argmax(acc[cand] + 0.15*(bt[cand] > fw-0.5))]
        s['cut'] = float(bt[k])
    else: s['cut'] = float(fw)
    s['t0'] = lines[s['lines'][0]]['t0']; s['t1'] = lines[s['lines'][-1]]['t1']

out = {
    'duration': B['duration'], 'beats': [float(x) for x in bt], 'accent': [round(float(a), 3) for a in acc],
    'energy': B['energy'], 'bass': B['bass'], 'tempoCurve': B['tempoCurve'],
    'sections': [{k: s[k] for k in ('name', 'cut', 't0', 't1', 'lines')} for s in sections if s['lines']],
    'lines': [{'t0': l['t0'], 't1': l['t1'], 'sungEnd': l['sungEnd'], 'section': l['section'],
               'words': l['words'], 'text': ' '.join(words[k]['text'] for k in l['words'])} for l in lines],
    'project': {k: CFG.get(k) for k in ('title', 'parasha', 'cover', 'hook', 'ringWord', 'keyWords', 'embraceWords', 'motifs', 'palette')},
    'words': [{'text': w['text'], 't': round(w['t'], 3), 'line': w['line'], 'quote': w['quote'],
               'qs': w['qs'], 'qe': w['qe']} for w in words],
}
# re-index section ids after dropping empty
json.dump(out, open('engine/timing.json', 'w'), ensure_ascii=False)
open('engine/timing.js', 'w').write('window.TIMING=' + json.dumps(out, ensure_ascii=False) + ';')

# ---------- 6. SRT with quote marks + word-precise line times ----------
def fmt(t):
    ms = int(round(t*1000)); return f'{ms//3600000:02}:{ms//60000%60:02}:{ms//1000%60:02},{ms%1000:03}'
os.makedirs('out', exist_ok=True)
with open('out/lyrics-quoted.srt', 'w', encoding='utf-8') as f:
    for i, l in enumerate(out['lines']):
        f.write(f"{i+1}\n{fmt(l['t0'])} --> {fmt(l['t1'])}\n{l['text']}\n\n")
for l in out['lines']:
    print(f"{l['t0']:7.2f} {l['t1']:7.2f}  {l['text']}")
print([(s['name'], round(s['cut'], 2)) for s in out['sections']])
