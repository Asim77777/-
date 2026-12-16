# Variable-tempo beat grid: local tempo curve (autocorr) -> DP beat tracker -> bar phase.
import json, re, sys, numpy as np, librosa
y,sr=librosa.load('data/song.wav',sr=22050); hop=128; fps=sr/hop
oenv=librosa.onset.onset_strength(y=y,sr=sr,hop_length=hop)
W=int(16*fps); cs=[];ps=[]
for s in range(0,len(oenv)-W,int(4*fps)):
    x=oenv[s:s+W]-oenv[s:s+W].mean(); ac=np.correlate(x,x,'full')[W-1:]
    lo,hi=int(1.76*fps),int(1.94*fps); k=lo+np.argmax(ac[lo:hi]); a,b,c=ac[k-1],ac[k],ac[k+1]
    ps.append((k+0.5*(a-c)/(a-2*b+c))/fps/4); cs.append((s+W/2)/fps)
ps=np.convolve(np.pad(ps,2,mode='edge'),np.ones(5)/5,'valid')
ft=librosa.frames_to_time(np.arange(len(oenv)),sr=sr,hop_length=hop)
bpm=60/np.interp(ft,cs,ps)
_,bf=librosa.beat.beat_track(onset_envelope=oenv,sr=sr,hop_length=hop,bpm=bpm,tightness=800,trim=False)
bt=librosa.frames_to_time(bf,sr=sr,hop_length=hop)
d=np.diff(bt); print('beats',len(bt),'interval min/med/max',d.min().round(3),np.median(d).round(3),d.max().round(3))
# bar phase
S=np.abs(librosa.stft(y,hop_length=hop)); fr=librosa.fft_frequencies(sr=sr)
kick=librosa.onset.onset_strength(S=librosa.amplitude_to_db(S[fr<120]),sr=sr,hop_length=hop)
srt=open('data/orig.srt').read()
st=sorted(set(float(h)*3600+float(m)*60+float(s)+float(ms)/1000 for h,m,s,ms in re.findall(r'(\d\d):(\d\d):(\d\d),(\d+) -->',srt)))
ks=[np.interp(bt[p::4],ft,kick).mean() for p in range(4)]
le=[np.median([np.min(abs(bt[p::4]-s)) for s in st]) for p in range(4)]
print('kick',np.round(ks,3),'line err',np.round(le,3))
ph=int(sys.argv[1]) if len(sys.argv)>1 else int(np.argmin(le))
b=json.load(open('data/beats.json'))
b.update(beats=[round(float(x),4) for x in bt],downbeats=[round(float(x),4) for x in bt[ph::4]],barPhase=ph,tempoCurve=[[round(c,2),round(60/p,2)] for c,p in zip(cs,ps)])
json.dump(b,open('data/beats.json','w')); print('phase',ph)
