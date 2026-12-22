"""Create the offline Japanese clips from Kokoro-82M v1.0 ONNX, using the jf_alpha voice."""
from pathlib import Path
import json, wave, re, sys
import numpy as np
import onnxruntime as ort
ROOT = Path(__file__).resolve().parents[1]
model = ROOT / '.tools/kokoro'
vocab = json.loads((model/'config.json').read_text(encoding='utf8'))['vocab']
options = ort.SessionOptions()
options.intra_op_num_threads = 4
session = ort.InferenceSession(str(model / 'model_quantized.onnx'),options,providers=['CPUExecutionProvider'])
voice=np.fromfile(model/'jf_alpha.bin',dtype=np.float32).reshape(-1,256)
alphabet = 'あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをんがぎぐげござじずぜぞだでどばびぶべぼぱぽっー'
ipa = 'a i ɯ e o ka kʲi kɯ ke ko sa ɕi sɨ se so ta ʨi ʦɨ te to na ɲi nɯ ne no ha çi ɸɯ he ho ma mʲi mɯ me mo ja jɯ jo ɾa ɾʲi ɾɯ ɾe ɾo βa o ɴ ɡa ɡʲi ɡɯ ɡe ɡo ʣa ʥi zɨ ʣe ʣo da de do ba bʲi bɯ be bo pa po ʔ ː'.split()
assert len(alphabet)==len(ipa)
table=dict(zip(alphabet,ipa))
table.update({' ':' ','茶':'ʨa','書':'ɕo'})
def phonemes(kana):
    out=''.join(table[c] for c in kana.replace('ちゃ','茶').replace('しょ','書').replace('こう','こー').replace('ろう','ろー'))
    return re.sub('ɴ(?=[kɡ])','ŋ',re.sub('ɴ(?=[tdn])','n',out))
def speak(phrase,stem,speed):
    ps=phonemes(phrase)+'.'
    ids=[vocab[c] for c in ps]
    feed={'input_ids':np.array([[0,*ids,0]],dtype=np.int64),'style':voice[len(ids):len(ids)+1],'speed':np.array([speed],dtype=np.float32)}
    samples=session.run(None,feed)[0].reshape(-1)
    peak=np.max(np.abs(samples))
    if not .005<peak<10:raise ValueError((phrase,float(peak)))
    active=np.flatnonzero(np.abs(samples)>.003*peak)
    audio=np.pad(samples[max(0,active[0]-600):active[-1]+1200],(1800,2600))
    with wave.open(str(out/(stem+'.wav')),'wb') as f:
        f.setparams((1,2,24000,0,'NONE','not compressed'))
        f.writeframes((audio*(26500/peak)).astype('<i2').tobytes())
    print(stem,phrase,ps,round(len(audio)/24000,2),flush=True)
out=ROOT/'assets/ja'
out.mkdir(exist_ok=True)
words=(ROOT/'assets/course.txt').read_text(encoding='utf8').splitlines()
sentences=(ROOT/'tests/readings.txt').read_text(encoding='utf8').splitlines()
assert len(sentences)==len(words)==46
for i,(line,sentence) in enumerate(zip(words,sentences)):
    if len(sys.argv)>1 and i not in map(int,sys.argv[1:]):continue
    a=line.split()


    speak(sentence,f's{i}',.9)
