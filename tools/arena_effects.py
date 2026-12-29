"""Original non-musical game effects. Run from the repository root with FFmpeg on PATH."""
import array, math, random, subprocess, sys
from pathlib import Path

root = Path("src/main/resources/assets/pulsecps")
rate = 48000
sin, tau, exp = math.sin, math.tau, math.exp
rng = random.Random(249)

def render(name, duration, effect):
    frames = round(rate * duration)
    signal = [effect(i / rate) * min(1, i / 90, (frames - 1 - i) / 550) for i in range(frames)]
    gain = 22000 / max(map(abs, signal))
    raw = array.array("h", (round(v * gain) for v in signal))
    if sys.byteorder != "little":
        raw.byteswap()
    if name == "whistle":
        (root / "whistle.pcm").write_bytes(raw.tobytes())
    subprocess.run(["ffmpeg","-v","error","-y","-f","s16le","-ar",str(rate),"-ac","1","-i","pipe:0",
                    "-c:a","libvorbis","-q:a","5",str(root/"sounds/phl"/(name+".ogg"))], input=raw.tobytes(),check=True)

def noise(alpha):
    previous = 0
    def step():
        nonlocal previous
        previous += alpha * (rng.uniform(-1, 1) - previous)
        return previous
    return step

def burst(t, center, width):
    return exp(-((t - center)/width)**2)

def crowd(name, seconds, density):
    low, high = noise(.045), noise(.31)
    pulses = [0.] * round(seconds*rate)
    for _ in range(density):
        start = rng.randrange(len(pulses))
        level = rng.uniform(.1,.65)
        for i in range(min(1400,len(pulses)-start)):
            pulses[start+i] += level * exp(-i/320)
    def sample(t):
        swell = sin(math.pi*t/seconds)**.7
        return swell * ((1.3 if density<300 else .25)*low() + high()*(.1+pulses[round(t*rate)]))
    render(name,seconds,sample)

def whistle(t):
    env = min(1,t*28)*min(1,max(0,(.91-t)*14))
    phase = tau*(2960*t + 1.5*sin(25*t) - 330*max(0,t-.81)**2)
    return env*(.8+.2*sin(t*181))*(sin(phase)+.36*sin(phase*1.058)+.09*rng.uniform(-1,1))

def horn(t):
    env = min(1,t*5)*min(1,max(0,(6.5-t)/1.15))
    phi = tau*(184*t - 1.15*(1-exp(-20*t)) - 4*max(0,t-5.3)**2)
    return env*math.tanh(sin(phi)+.56*sin(1.025*phi)+.5*sin(2*phi)+.26*sin(4*phi))

def impact(t, f):
    if t<0:return 0
    return .66*exp(-190*t)*rng.uniform(-1,1)+exp(-46*t)*(.45*sin(tau*f*t)+.21*sin(tau*2.7*f*t))

render("whistle",.96,whistle)
render("siren",6.5,horn)
crowd("period2",2.4,110)
crowd("period3",2.8,245)
crowd("period1",2.6,560)
for i in range(3):
    render("hit"+str(i),.22,lambda t:impact(t,370+i*105))
air=noise(.19)
render("inspect",.46,lambda t:air()*burst(t,.17,.074))
# Each tactical caption has a different knock pattern. No speech samples.
for kit in range(4):
    for action,times in enumerate(((0,.075), (0,), (0,.16,.32), (0,.05,.11,.21))):
        render(f"kit{kit}_{action}",.65,lambda t:sum(impact(t-delay,470+kit*200) for delay in times))
