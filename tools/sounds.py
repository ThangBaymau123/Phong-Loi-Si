"""Synthesize four original mono effects for positional playback. Needs NumPy and ffmpeg."""
from pathlib import Path
import subprocess
import numpy as np

rate=44100
rng=np.random.default_rng(17893)
folder=Path("build/legacy-sounds")
folder.mkdir(parents=True,exist_ok=True)
def noise(t,low,high):
    f=np.fft.rfftfreq(len(t),1/rate)
    spec=np.fft.rfft(rng.normal(size=len(t)))
    v=np.fft.irfft(spec*np.exp(-(f/high)**2)*(1-np.exp(-(f/low)**2)),n=len(t))
    return v/v.std()
def env(t,onset,rise,decay):
    x=np.maximum(0,t-onset)
    return (1-np.exp(-x/rise))*np.exp(-x/decay)
def write(name,v):
    v=np.tanh(v*1.7)
    v[-2500:]*=np.linspace(1,0,2500)
    subprocess.run(['ffmpeg','-v','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','pipe:0',
                    '-c:a','libvorbis','-q:a','6',str(folder/(name+'.ogg'))],input=(v*.88).astype('<f4').tobytes(),check=True)
t=np.arange(rate*3)/rate
rumble=noise(t,37,122)*env(t,.018,.045,.66)*.53+noise(t,101,430)*env(t,.01,.002,.19)*.26
for start,vol in [(0,.32),(.041,.22),(.12,.09),(.31,.058),(.55,.037)]:
    rumble+=noise(t,530,6300)*env(t,start,.0009,.041)*vol
    rumble+=noise(t,40,172)*env(t,start,.017,.34)*vol
rumble+=np.sin(2*np.pi*(41*t+13*(1-np.exp(-3*t))))*env(t,0,.03,.43)*.39
write("rumble",rumble)
for name,duration,base,end,vol in [('unfurl',1.43,285,804,.9),('fold',1.28,760,206,.66),('surge',1.53,390,102,.76)]:
    t=np.arange(round(duration*rate))/rate
    s=noise(t,78,620)*env(t,.018,.088,.205)*.46
    s+=noise(t,460,4100)*env(t,.06,.12,.17)*.31
    for start in [.01,.096,.189,.273,.331]:
        s+=noise(t,1220,7500)*env(t,start,.003,.033)*.125
    angle=2*np.pi*(end*t+(base-end)*.23*(1-np.exp(-t/.23)))
    s+=np.sin(angle)*env(t,0,.09,.147)*.204
    if name!='surge':
        for i,freq in enumerate(([587.33,880,1174.66] if name=='unfurl' else [880,587.33,440])):
            s+=np.sin(t*2*np.pi*freq)*env(t,.115+.059*i,.013,.244)*.113
    else:
        s+=noise(t,55,222)*env(t,0,.012,.19)*.48
    write(name,s*vol)
