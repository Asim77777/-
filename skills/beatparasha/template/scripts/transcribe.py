import json, sys
from faster_whisper import WhisperModel
wav, out, model = sys.argv[1], sys.argv[2], sys.argv[3]
m = WhisperModel(model, device="cpu", compute_type="int8", cpu_threads=4)
import soundfile as sf
audio,_ = sf.read(wav, dtype="float32")
segs, info = m.transcribe(audio, language="he", word_timestamps=True, vad_filter=False,
                          beam_size=5, condition_on_previous_text=False)
words = []
for s in segs:
    for w in s.words:
        words.append({"w": w.word.strip(), "s": round(w.start,3), "e": round(w.end,3), "p": round(w.probability,3)})
    print(f"{s.start:7.2f}-{s.end:7.2f} {s.text}", flush=True)
json.dump(words, open(out,"w"), ensure_ascii=False, indent=0)
print("DONE", len(words))
