# Prompted Whisper re-passes for windows the first pass missed or garbled.
# Windows and prompts come from data/project.json "extraPasses": [{start, end, prompt}].
import json, soundfile as sf
from faster_whisper import WhisperModel
cfg = json.load(open('data/project.json', encoding='utf-8'))
jobs = cfg.get('extraPasses', [])
out = []
if jobs:
    m = WhisperModel('large-v3', device='cpu', compute_type='int8', cpu_threads=4)
    a, sr = sf.read('data/song16.wav', dtype='float32')
    for j in jobs:
        s0, s1 = j['start'], j['end']
        segs, _ = m.transcribe(a[int(s0*sr):int(s1*sr)], language='he', word_timestamps=True, initial_prompt=j.get('prompt'), beam_size=5, condition_on_previous_text=False)
        for s in segs:
            print(f'{s0+s.start:7.2f}  {s.text}', flush=True)
            for w in s.words: out.append({'w': w.word.strip(), 's': round(s0+w.start, 3), 'e': round(s0+w.end, 3), 'p': round(w.probability, 3)})
json.dump(out, open('data/whisper_extra.json', 'w'), ensure_ascii=False)
print('extra words', len(out))
