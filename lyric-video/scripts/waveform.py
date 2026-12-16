# Add a 1200-column RMS waveform of the song to timing.json/timing.js (for the timeline UI).
import json, numpy as np, librosa
y, sr = librosa.load('data/song.wav', sr=22050)
N = 1200; seg = np.array_split(y, N)
w = np.array([np.sqrt(np.mean(s**2)) for s in seg]); w = np.clip(w / np.percentile(w, 99), 0, 1)
T = json.load(open('engine/timing.json')); T['wave'] = [round(float(x), 3) for x in w]
json.dump(T, open('engine/timing.json', 'w'), ensure_ascii=False)
open('engine/timing.js', 'w').write('window.TIMING=' + json.dumps(T, ensure_ascii=False) + ';')
print('wave', len(w))
