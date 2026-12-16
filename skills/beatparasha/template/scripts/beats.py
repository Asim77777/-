import json, sys, numpy as np, librosa
wav, out = sys.argv[1], sys.argv[2]
y, sr = librosa.load(wav, sr=22050, mono=True)
dur = len(y)/sr
hop = 512
oenv = librosa.onset.onset_strength(y=y, sr=sr, hop_length=hop)
tempo, beats = librosa.beat.beat_track(onset_envelope=oenv, sr=sr, hop_length=hop, tightness=120)
bt = librosa.frames_to_time(beats, sr=sr, hop_length=hop)
onsets = librosa.onset.onset_detect(onset_envelope=oenv, sr=sr, hop_length=hop, backtrack=False, units='time')
# downbeat phase: choose phase (0..3) maximizing low-frequency energy at beats
S = np.abs(librosa.stft(y, hop_length=hop))
freqs = librosa.fft_frequencies(sr=sr)
low = S[freqs<150].sum(0)
bf = beats[beats < len(low)]
scores = [low[bf[p::4]].mean() for p in range(4)]
phase = int(np.argmax(scores))
down = bt[phase::4]
# energy per 1/30s
rms = librosa.feature.rms(y=y, hop_length=hop)[0]
t_rms = librosa.frames_to_time(np.arange(len(rms)), sr=sr, hop_length=hop)
fps=30; tf = np.arange(0, dur, 1/fps)
e = np.interp(tf, t_rms, rms); e = e/ (np.percentile(e,99)+1e-9); e=np.clip(e,0,1)
lowe = np.interp(tf, librosa.frames_to_time(np.arange(len(low)),sr=sr,hop_length=hop), low); lowe=np.clip(lowe/np.percentile(lowe,99),0,1)
json.dump({"duration":dur,"tempo":float(np.atleast_1d(tempo)[0]),"beats":[round(x,3) for x in bt],
           "downbeats":[round(x,3) for x in down],"onsets":[round(x,3) for x in onsets],
           "energy":[round(float(x),3) for x in e],"bass":[round(float(x),3) for x in lowe]}, open(out,"w"))
print("tempo", tempo, "beats", len(bt), "phase", phase, scores, "onsets", len(onsets))
print("first beats", bt[:12])
