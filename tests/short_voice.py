from pathlib import Path
import sys,wave
import numpy as np
from scipy.signal import resample_poly
sys.path.insert(0,'.tools/tts')
import pyopenjtalk as jt
jt.DEFAULT_HTS_VOICE=b'.tools/tts/pyopenjtalk/htsvoice/mei_normal.htsvoice'
out=Path('assets/ja')
out.mkdir(exist_ok=True)
for i,line in enumerate(Path("assets/course.txt").read_text(encoding='utf8').splitlines()):
    a=line.split()
    for key,word in [('k',chr(ord(a[0])+96)),('w',a[3])]:
        if i==44 and key=='k':word='オ'
        if i==45 and key=='k':word='ンー'
        if i==42 and key=='w':word='ローソク'
        if i==40 and key=='w':word='ルス'
        if i==33 and key=='w':word='メガネ'
        if i==44 and key=='w':word='本を読む'
        kw={'use_sudachi_kanji_yomi':False}
        sound,sr=jt.tts(word,speed=.63 if key=='k' else .86,**kw)
        print(key+str(i),word,jt.g2p(word,kana=True,**kw))
        sound=resample_poly(sound,24000,sr)
        peak=np.max(abs(sound))
        idx=np.flatnonzero(abs(sound)>.002*peak)
        audio=np.pad(sound[max(0,idx[0]-1000):idx[-1]+1500],(1200,1800))
        with wave.open(str(out/(key+str(i)+'.wav')),'wb') as f:
            f.setparams((1,2,24000,0,'NONE','not compressed'))
            f.writeframes((audio*26000/peak).astype('<i2').tobytes())
