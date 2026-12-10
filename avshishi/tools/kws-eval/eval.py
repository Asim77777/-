"""Offline check of the "אבשישי" wake word with sherpa-onnx keyword-spotting models.

Runs in CI (see .github/workflows/avshishi-kws-eval.yml). It synthesises the wake word and
ordinary Hebrew sentences with a Hebrew TTS voice (used only for this test, never shipped),
adds noise and pitch/speed changes, and reports, for each model, spelling, boost and threshold:
how many wake words were caught and how many false alarms fired on speech without it.

Synthetic speech is only a sanity check: the real test is the owner's own voice on the phone.
"""
import json
import os
import sys
import time

import numpy as np
import onnxruntime as ort
import sherpa_onnx

SR = 16000
RNG = np.random.default_rng(7)

POSITIVE_TEXTS = [
    "אבשישי",
    "אבשישי",
    "היי אבשישי",
    "אבשישי מה השעה",
    "אבשישי תזכיר לי מחר",
    "טוב אבשישי",
    "אבשישי אתה שומע",
]

NEGATIVE_TEXTS = [
    "מה השעה עכשיו", "תזכיר לי מחר בבוקר להתקשר לרופא", "אני הולך לסופר לקנות חלב ולחם",
    "ביום שישי אנחנו נוסעים לסבתא", "אבא שלי עובד בבית חולים", "אבישי הגיע הביתה מוקדם",
    "שישי שבת אנחנו בבית", "אבשלום קרא את העיתון", "בשישי בבוקר יש שוק", "שש ושישים שקלים",
    "הילדים משחקים בחצר", "הפגישה נדחתה לשבוע הבא", "תשלח לי את המסמך במייל", "איך מזג האוויר היום",
    "אני צריך להטעין את הטלפון", "המכונית חונה ליד הבית", "שמעתי שיר יפה ברדיו", "אמא מבשלת ארוחת ערב",
    "הרכבת יוצאת בשמונה וחצי", "בוא נלך לים אחרי העבודה", "אבשי הוא שם של חבר שלי", "שישים אנשים הגיעו לחתונה",
    "תפתח את החלון בבקשה", "איפה שמתי את המפתחות", "אני אוהב קפה שחור בלי סוכר", "המחשב עובד לאט היום",
    "בשבוע הבא יש חג", "הכלב נובח כל הלילה", "צריך לקנות מתנה לדני", "השעון מצלצל בשש",
    "אבשישה זה לא מילה", "היא שישית בתור", "אבן שישה קילו", "אב בית שוחח עם השכנים",
    "תקרא לי את החדשות", "מה יש לאכול במקרר", "אני אחזור בעוד חצי שעה", "הטיסה נוחתת בלילה",
    "השכן ביקש עזרה עם הארונות", "בוקר טוב לכולם", "ערב טוב ושבוע טוב", "נתראה מחר בעבודה",
]


def mms_tts(model_path, config_path):
    cfg = json.load(open(config_path, encoding="utf-8"))
    ids_map = cfg["phoneme_id_map"]
    blank = ids_map[cfg["blank"]]
    tts_sr = int(cfg.get("audio", {}).get("sample_rate", cfg.get("sample_rate", SR)))
    print("TTS sample rate:", tts_sr)
    sess = ort.InferenceSession(model_path, providers=["CPUExecutionProvider"])
    inputs = [i.name for i in sess.get_inputs()]
    print("TTS inputs:", [(i.name, i.shape, i.type) for i in sess.get_inputs()])

    def say(text):
        ids = [blank]
        for ch in text:
            if ch in ids_map:
                ids += [ids_map[ch], blank]
        feed = {}
        arr = np.array([ids], dtype=np.int64)
        for name in inputs:
            if name in ("input_ids", "input", "text", "x"):
                feed[name] = arr
            elif name == "attention_mask":
                feed[name] = np.ones_like(arr)
            elif name in ("input_lengths", "text_lengths", "x_length"):
                feed[name] = np.array([arr.shape[1]], dtype=np.int64)
            elif name == "scales":
                feed[name] = np.array([0.667, 1.0, 0.8], dtype=np.float32)
            elif name == "noise_scale":
                feed[name] = np.array([0.667], dtype=np.float32)
            elif name == "length_scale":
                feed[name] = np.array([1.0], dtype=np.float32)
            elif name == "noise_scale_w":
                feed[name] = np.array([0.8], dtype=np.float32)
        missing = [n for n in inputs if n not in feed]
        if missing:
            raise SystemExit(f"TTS input not understood: {missing}")
        out = np.asarray(sess.run(None, feed)[0], dtype=np.float32).reshape(-1)
        if tts_sr != SR:
            out = np.interp(np.linspace(0, len(out) - 1, int(len(out) * SR / tts_sr)), np.arange(len(out)), out).astype(np.float32)
        return out

    return say


def stretch(x, factor):
    """Resample: factor < 1 = lower and slower (a deeper voice), > 1 = higher and faster."""
    n = int(len(x) / factor)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x).astype(np.float32)


def with_noise(x, snr_db):
    if snr_db is None:
        return x
    p = np.mean(x ** 2) + 1e-9
    noise = RNG.normal(0, np.sqrt(p / (10 ** (snr_db / 10))), len(x)).astype(np.float32)
    return x + noise


def pad(x, before=0.6, after=0.8):
    return np.concatenate([np.zeros(int(before * SR), np.float32), x, np.zeros(int(after * SR), np.float32)])


def spot(kws, keywords, audio):
    s = kws.create_stream(keywords)
    s.accept_waveform(SR, audio)
    s.input_finished()
    hits = []
    while kws.is_ready(s):
        kws.decode_stream(s)
        r = kws.get_result(s)
        if r:
            hits.append(r)
            kws.reset_stream(s)
    return hits


def model_files(d):
    def pick(prefix):
        names = sorted(f for f in os.listdir(d) if f.startswith(prefix) and f.endswith(".onnx"))
        int8 = [f for f in names if ".int8." in f]
        return os.path.join(d, (int8 or names)[0])
    return dict(encoder=pick("encoder"), decoder=pick("decoder"), joiner=pick("joiner"), tokens=os.path.join(d, "tokens.txt"))


def as_keyword_tokens(tokens):
    """The recognizer reports a word start as a leading space; tokens.txt spells it "▁"."""
    return ["▁" + t.strip() if t[:1].isspace() else t.strip() for t in tokens if t.strip()]


def main():
    sys.stdout.reconfigure(line_buffering=True)
    root = sys.argv[1]
    say = mms_tts(os.path.join(root, "tts/model.onnx"), os.path.join(root, "tts/config.json"))

    t0 = time.time()
    positives = []  # (label, audio)
    for text in POSITIVE_TEXTS:
        for factor in (0.85, 1.0, 1.12):
            base = stretch(say(text), factor)
            for snr in (None, 15, 8):
                positives.append((f"{text}|x{factor}|snr{snr}", pad(with_noise(base, snr))))
    negatives = [pad(with_noise(stretch(say(t), f), 20)) for t in NEGATIVE_TEXTS for f in (0.9, 1.08)]
    neg_audio = np.concatenate(negatives)
    neg_minutes = len(neg_audio) / SR / 60
    print(f"synthesised {len(positives)} wake-word clips and {neg_minutes:.1f} min of other speech in {time.time() - t0:.0f}s")

    d = os.path.join(root, "en")
    f = model_files(d)
    bpe = os.path.join(d, "bpe.model")

    # 1. Enrollment, as the app's calibration does it: four fresh recordings of the bare word,
    #    transcribed by the same small model. What it hears becomes a candidate spelling.
    rec = sherpa_onnx.OnlineRecognizer.from_transducer(
        tokens=f["tokens"], encoder=f["encoder"], decoder=f["decoder"], joiner=f["joiner"],
        num_threads=2, decoding_method="greedy_search", model_type="zipformer2",
    )

    def transcribe(audio):
        s = rec.create_stream()
        s.accept_waveform(SR, audio)
        s.accept_waveform(SR, np.zeros(SR // 2, np.float32))
        s.input_finished()
        while rec.is_ready(s):
            rec.decode_stream(s)
        return rec.tokens(s)

    # The engine stops the process on an unknown token, so every spelling is checked first,
    # as the app does.
    with open(f["tokens"], encoding="utf-8") as fh:
        vocab = {line.split()[0] for line in fh if line.strip()}

    enroll = [pad(say("אבשישי")) for _ in range(4)]
    learned = []
    for i, a in enumerate(enroll):
        tk = as_keyword_tokens(transcribe(a))
        unknown = [t for t in tk if t not in vocab]
        print(f"enrollment {i}: heard {' '.join(tk)!r}" + (f" (unknown tokens {unknown}, skipped)" if unknown else ""))
        if not unknown and 3 <= len(tk) <= 12 and " ".join(tk) not in learned:
            learned.append(" ".join(tk))
    for label, audio in positives[:6]:
        print(f"  sample {label}: heard {' '.join(as_keyword_tokens(transcribe(audio)))!r}")

    words = ["OF SHE SHE", "OFF SHE SHE", "AS SHE SHE", "HAVE SHE SHE", "UP SHE SHE", "OF SHE SHEA",
             "OF SHE SHE E", "ABS SHE SHE", "AVI SHE SHE", "OF SHE SEE", "OF SEE SHE", "AV SHE SHE"]
    toks = [t for t in sherpa_onnx.text2token(words, tokens=f["tokens"], tokens_type="bpe", bpe_model=bpe)]
    spellings = [" ".join(t) for t in toks]
    bad = [sp for sp in spellings if any(t not in vocab for t in sp.split())]
    assert not bad, f"unknown tokens in {bad}"
    origin = {}
    for i, l in enumerate(learned):
        if l not in spellings:
            origin[len(spellings)] = i
            spellings.append(l)
            words.append(f"(learned {i})")
    print(f"\n### en-gigaspeech  ({os.path.basename(f['encoder'])})")
    for w, sp in zip(words, spellings):
        print(f"  {w!r:18} -> {sp}")

    for score in (2.0, 3.0):
        for thr in (0.02, 0.04, 0.06, 0.08, 0.12, 0.18):
            kw_file = os.path.join(root, "kw-en.txt")
            with open(kw_file, "w", encoding="utf-8") as fh:
                for i, sp in enumerate(spellings):
                    fh.write(f"{sp} :{score} #{thr} @s{i}\n")
            kws = sherpa_onnx.KeywordSpotter(
                tokens=f["tokens"], encoder=f["encoder"], decoder=f["decoder"], joiner=f["joiner"],
                keywords_file=kw_file, num_threads=2, keywords_score=score, keywords_threshold=thr,
                num_trailing_blanks=1, max_active_paths=4,
            )
            per_spelling = [0] * len(spellings)
            fa_spelling = [0] * len(spellings)
            caught = {None: 0, 15: 0, 8: 0}
            total = {None: 0, 15: 0, 8: 0}
            learned_only = 0
            for label, audio in positives:
                snr = None if label.endswith("snrNone") else int(label.rsplit("snr", 1)[1])
                total[snr] += 1
                hits = {int(h[1:]) for h in spot(kws, "", audio) if h.startswith("s") and h[1:].isdigit()}
                if hits:
                    caught[snr] += 1
                    if all(h in origin for h in hits):
                        learned_only += 1
                for h in hits:
                    per_spelling[h] += 1
            false_alarms = 0
            for a in negatives:
                for h in spot(kws, "", a):
                    false_alarms += 1
                    if h.startswith("s") and h[1:].isdigit():
                        fa_spelling[int(h[1:])] += 1
            print(
                f"  boost {score:.1f} thr {thr:.2f}: caught {sum(caught.values())}/{len(positives)} "
                f"(clean {caught[None]}/{total[None]}, 15dB {caught[15]}/{total[15]}, 8dB {caught[8]}/{total[8]}; "
                f"only by learned {learned_only}) | false alarms {false_alarms} in {neg_minutes:.1f} min"
            )
            print(f"      hits by spelling {per_spelling}  false alarms by spelling {fa_spelling}")


if __name__ == "__main__":
    main()
