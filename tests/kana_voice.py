"""Split the spoken gojuon recording by Kaori sensei, Linkup Nippon.
Pass the original Gojuon.mp3 path as the first argument. Requires soundfile, numpy, scipy.
"""
import hashlib
import sys
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import resample_poly

source = Path(sys.argv[1])
if hashlib.sha256(source.read_bytes()).hexdigest() != "534b69a34cb6590543ffd665c59ad22883ff949a64822df8e8bf62dd22ec2e5a":
    raise ValueError("Unexpected audio edition. Check the source and order before replacing clips.")
samples, rate = sf.read(source, always_2d=True)
samples = resample_poly(samples.mean(axis=1), 24000, rate)
loud = np.flatnonzero(np.abs(samples) > 0.015)
regions = [r for r in np.split(loud, np.where(np.diff(loud) > 4600)[0] + 1) if len(r) > 60]
letters = ''.join(row.split()[0] for row in Path('assets/course.txt').read_text('utf8').splitlines())
assert letters == 'あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをん'
assert len(regions) == len(letters)
for i, r in enumerate(regions):
    clip = samples[r[0] - 3200:r[-1] + 3200].copy()
    assert 8500 < len(clip) < 25000
    ramp = np.linspace(0, 1, 500)
    clip[:500] *= ramp
    clip[-500:] *= ramp[::-1]
    gain = min(0.86 / np.max(np.abs(clip)), 0.113 / np.sqrt(np.mean(clip**2)))
    sf.write(f'assets/ja/k{i}.wav', clip * gain, 24000, subtype='PCM_16')
