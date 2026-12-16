import json, soundfile as sf
from faster_whisper import WhisperModel
m = WhisperModel('large-v3', device='cpu', compute_type='int8', cpu_threads=4)
a,sr = sf.read('data/song16.wav', dtype='float32')
jobs = [(13.0, 31.0, 'בְּאֶרֶץ מִצְרַיִם, מוּל מֶלֶךְ רָשָׁע, יְהוּדָה נִגַּשׁ, אֶת קוֹלוֹ הוּא מַשְׁמִיעַ. עַל אַבָּא זָקֵן, עַל אָח שֶׁנִּשְׁאַר, מוּכָן הוּא לְשַׁלֵּם, רַק שֶׁלֹּא יִשָּׁבֵר.'),
        (77.0, 85.0, 'אֲנִי יוֹסֵף! קוֹלוֹ נִשְׁבַּר')]
out = []
for s0, s1, pr in jobs:
    segs,_ = m.transcribe(a[int(s0*sr):int(s1*sr)], language='he', word_timestamps=True, initial_prompt=pr, beam_size=5, condition_on_previous_text=False)
    for s in segs:
        print(s0+s.start, s.text, flush=True)
        for w in s.words: out.append({'w': w.word.strip(), 's': round(s0+w.start,3), 'e': round(s0+w.end,3), 'p': round(w.probability,3)})
json.dump(out, open('data/whisper_extra.json','w'), ensure_ascii=False)
