"""Original short, non-vocal supporter stings. Run from project root with Python and FFmpeg."""
from pathlib import Path
import math,random,subprocess,array
assets=Path('src/main/resources/assets/pulsecps/sounds/phl')
rate=32000
notes=[(0,7,12),(0,3,7,10),(12,7,12),(0,4,7,12),(7,3,0),(0,5,9),(7,12,14,12),(0,10,7,12)]
for k,melody in enumerate(notes):
    samples=[0.]*(rate*3//2)
    rand=random.Random(k)
    for j,key in enumerate(melody):
        start=int(rate*j*(.23 if len(melody)==3 else .17))
        f=196*2**((key+k%4)/12)
        for i in range(int(rate*.82)):
            t=i/rate
            def wave(r):return math.sin(math.tau*r*t)
            tone=sum((wave(f*d)+.32*wave(2*f*d)+.09*wave(3*f*d)) for d in (.996,1.005))*.14
            tone*=min(t*85,1)*math.exp(-t*(4.5 if j==len(melody)-1 else 9.5))
            drum=.24*math.sin(math.tau*(69*t-20*t*t))*math.exp(-t*14)
            clap=rand.uniform(-1,1)*(.12 if j%2 else .04)*math.exp(-t*33)
            samples[start+i]+=tone+drum+clap
    raw=array.array('h',(round(29000*max(-1,min(1,v))) for v in samples))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','s16le','-ar',str(rate),'-ac','1','-i','pipe:0',
      '-af','afade=t=out:st=1.15:d=0.25','-c:a','libvorbis','-q:a','5',str(assets/f'fan{k}.ogg')],input=raw.tobytes(),check=True)
