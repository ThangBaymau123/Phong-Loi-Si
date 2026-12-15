"""Build mono positional cues from the supplied 77.83 s stereo screen recording.
Usage: python tools/film_sounds.py path/to/recording.mp4 (FFmpeg, NumPy, SciPy).
Only the rendered effects go into the game.
"""
from pathlib import Path
import subprocess, sys
import numpy as np
from scipy import signal, ndimage

rate=48000
target=Path("src/main/resources/assets/phongloisi/sounds")
track=np.frombuffer(subprocess.check_output(["ffmpeg","-v","error","-i",sys.argv[1],
               "-vn","-ac","2","-ar",str(rate),"-f","f32le","-"]),dtype="<f4").reshape(-1,2)
if abs(len(track)/rate-77.803)>.1:
    raise ValueError("Cuts are specific to the supplied recording")
def cut(start,end,hp,lp,attack,release,side=0.17,clean=.6):
    # Slightly favor the off-centre effects and attenuate steady musical tones
    # with a soft time/frequency median mask. Retain the transients and low end.
    x=track[round(rate*start):round(rate*end)].astype(float)
    y=x.mean(1)+side*(x[:,0]-x[:,1])
    f,t,z=signal.stft(y,rate,nperseg=1536,noverlap=1280)
    mag=np.abs(z)
    sustained=ndimage.median_filter(mag,size=(1,37))
    transient=ndimage.median_filter(mag,size=(11,1))
    mask=transient**2/(transient**2+sustained**2+1e-14)
    mask=ndimage.gaussian_filter(mask,(1.25,1.5))
    z*=1-clean*(1-mask)*np.clip(f[:,None]/240,.32,1)
    y=signal.istft(z,rate,nperseg=1536,noverlap=1280)[1][:len(y)]
    sos=signal.butter(3,[hp,lp],btype="bandpass",fs=rate,output="sos")
    y=signal.sosfilt(sos,y)
    t=np.arange(len(y))/rate
    y*=np.sin(np.minimum(1,t/attack)*np.pi/2)**2
    y*=np.sin(np.minimum(1,t[::-1]/release)*np.pi/2)**2
    return y/(np.sqrt(np.mean(y*y))+1e-9)

def cue(name,*layers):
    output=np.zeros(max(round(offset*rate)+len(y) for offset,level,y in layers))
    for offset,level,y in layers:
        i=round(offset*rate)
        output[i:i+len(y)]+=level*y
    y=.94*np.tanh(output*.205/np.sqrt(np.mean(output**2)))
    subprocess.run(["ffmpeg","-y","-v","error","-f","f32le","-ar",str(rate),"-ac","1","-i","-",
                    "-c:a","libvorbis","-q:a","7",str(target/(name+".ogg"))],
                   input=y.astype("<f4").tobytes(),check=True)

# Wind sweeps in the first escape and the downstroke before the ring of light.
cue("flap1",(0,1,cut(8.31,8.98,75,2900,.13,.32,.24,.78)))
cue("flap2",(0,1,cut(9.06,9.68,72,3500,.11,.34,-.23,.78)))
cue("flap3",(0,1,cut(58.71,59.305,65,3050,.16,.22,.34,.75)))
cue("unfurl",(0,1,cut(.32,1.795,49,14500,.12,.47)),
             (.13,.43,cut(70.22,70.77,160,15500,.1,.19)))
cue("fold",(0,1,cut(16.595,17.575,68,8500,.10,.44,-.16)))
cue("lift",(0,1,cut(7.42,8.33,57,9400,.065,.45)))
cue("rumble",(0,1,cut(67.205,68.38,38,4100,.09,.60,-.25)),
              (.04,.35,cut(61.53,62.21,2300,14900,.09,.36)))
cue("surge",(0,1,cut(71.69,72.87,47,14500,.07,.41)))
cue("blink",(0,1,cut(70.825,71.69,38,16800,.045,.31)),
            (.15,.64,cut(15.47,16.425,600,15800,.015,.36,-.22)))

cue("land",(0,1,cut(69.16,69.85,43,4200,.032,.46,-.13)),
           (.04,.32,cut(8.00,8.40,1500,10600,.026,.25)))
