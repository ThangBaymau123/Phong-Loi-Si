"""Reconstruct audio from the actual sound events logged by the isolated smoke client."""
import re,sys,subprocess
from pathlib import Path
frames=Path("run-smoke/screenshots")
sounds=Path("src/main/resources/assets/phongloisi/sounds")
log=Path(sys.argv[1] if len(sys.argv)>1 else "run-smoke/logs/latest.log").read_text(encoding="utf-8",errors="replace")
args=['ffmpeg','-y','-nostdin','-v','error','-framerate','20','-start_number','20','-i',str(frames/'final14-%04d.png')]
mix=[]
for tick,sample,volume,pitch in re.findall(r"CUE (\d+) (\w+) ([.0-9]+) ([.0-9]+)",log):
    if not 20<=int(tick)<565: continue
    i=len(mix)+1
    args.extend(['-i',str(sounds/(sample+'.ogg'))])
    rate=round(48000*float(pitch))
    mix.append(f'[{i}:a]asetrate={rate},aresample=48000,adelay={(int(tick)-20)*50},volume={volume}[s{i}]')
n=len(mix)
if not n: raise ValueError("No sound events in the test log")
mix.append(''.join(f'[s{i+1}]' for i in range(n))+f'amix=inputs={n}:normalize=0,alimiter=limit=0.94,apad,afade=t=out:st=26.8:d=0.45[a]')
subprocess.run(args+['-filter_complex',';'.join(mix),'-map','0:v','-map','[a]','-c:v','libx264','-crf','15','-pix_fmt','yuv420p','-preset','fast','-c:a','aac','-b:a','160k','-shortest','-movflags','+faststart','Phong-Loi-Si-1.4.mp4'],check=True)
