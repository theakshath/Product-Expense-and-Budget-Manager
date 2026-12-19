import numpy as np
import soundfile as sf
from scipy.signal import butter, filtfilt

SR = 48000
DURATION = 104.0
N = int(SR * DURATION)
t = np.linspace(0, DURATION, N, endpoint=False)

def soft_pad_voice(freq, amp=1.0):
    # Warm detuned saw/sine blend with slow LFO
    lfo = 1.0 + 0.002 * np.sin(2 * np.pi * 0.25 * t)
    s = (
        0.55 * np.sin(2 * np.pi * freq * lfo * t)
        + 0.25 * np.sin(2 * np.pi * freq * 1.003 * t)
        + 0.15 * np.sin(2 * np.pi * freq * 0.997 * t)
        + 0.10 * np.sin(2 * np.pi * freq * 2.0 * t)
    )
    return amp * s

# 90 BPM -> 1 bar (4 beats) = 2.6667s; 2 bars per chord = 5.3333s
BAR_SEC = 60.0 / 90.0 * 4.0
CHORD_SEC = BAR_SEC * 2.0

# Cmaj9, Am9, Fmaj9, G6 (in Hz)
chords = [
    [130.81, 196.00, 246.94, 293.66, 329.63],  # Cmaj9
    [110.00, 164.81, 220.00, 246.94, 261.63],  # Am9
    [87.31,  174.61, 220.00, 261.63, 329.63],  # Fmaj9
    [98.00,  196.00, 246.94, 293.66, 329.63],  # G6
]

pad_L = np.zeros(N, dtype=np.float64)
pad_R = np.zeros(N, dtype=np.float64)
bass = np.zeros(N, dtype=np.float64)
pluck = np.zeros(N, dtype=np.float64)

num_chords = int(np.ceil(DURATION / CHORD_SEC))
for idx in range(num_chords):
    c = chords[idx % len(chords)]
    start_s = idx * CHORD_SEC
    end_s = min((idx + 1) * CHORD_SEC, DURATION)
    i0, i1 = int(start_s * SR), int(end_s * SR)
    seg_len = i1 - i0
    if seg_len <= 0:
        continue
    lt = np.linspace(0, end_s - start_s, seg_len, endpoint=False)
    # Smooth envelope per chord
    fade_len = min(int(0.45 * SR), seg_len // 3)
    env = np.ones(seg_len)
    if fade_len > 0:
        env[:fade_len] = np.linspace(0, 1, fade_len)
        env[-fade_len:] = np.linspace(1, 0, fade_len)

    # Pad chord
    for v_i, f in enumerate(c[1:]):
        pan = 0.35 + 0.3 * (v_i / max(1, len(c) - 2))
        wave = (
            0.6 * np.sin(2 * np.pi * f * lt)
            + 0.25 * np.sin(2 * np.pi * (f * 1.0025) * lt)
            + 0.15 * np.sin(2 * np.pi * (f * 2.0) * lt)
        ) * env
        pad_L[i0:i1] += wave * (1.0 - pan) * 0.12
        pad_R[i0:i1] += wave * pan * 0.12

    # Warm sub-bass root
    bass_env = np.exp(-lt * 0.45) * env
    bass[i0:i1] += np.sin(2 * np.pi * c[0] * lt) * bass_env * 0.24

    # Soft eighth-note fintech pulse / arpeggio
    step_sec = 60.0 / 90.0 / 2.0  # 8th note = 0.3333s
    arp_notes = [c[1] * 2, c[2] * 2, c[3] * 2, c[4] * 2, c[3] * 2, c[2] * 2]
    n_steps = int((end_s - start_s) / step_sec)
    for s_idx in range(n_steps):
        st = s_idx * step_sec
        si0 = i0 + int(st * SR)
        si1 = min(i1, si0 + int(0.42 * SR))
        if si1 <= si0:
            continue
        pt = np.linspace(0, (si1 - si0) / SR, si1 - si0, endpoint=False)
        note_f = arp_notes[s_idx % len(arp_notes)]
        p_env = np.exp(-pt * 7.5) * (1.0 - np.exp(-pt * 180.0))
        p_wave = (0.75 * np.sin(2 * np.pi * note_f * pt) + 0.25 * np.sin(2 * np.pi * note_f * 2 * pt)) * p_env
        pluck[si0:si1] += p_wave * 0.09

# Low-pass filter pad for warmth
b, a = butter(3, 1800 / (0.5 * SR), btype='low')
pad_L = filtfilt(b, a, pad_L)
pad_R = filtfilt(b, a, pad_R)

# Stereo mix
mix_L = pad_L + bass * 0.9 + pluck * 0.85
mix_R = pad_R + bass * 0.9 + np.roll(pluck, int(0.012 * SR)) * 0.85

# Global fade-in (2.0s) & fade-out (3.5s)
fi = int(2.0 * SR)
fo = int(3.5 * SR)
mix_L[:fi] *= np.linspace(0, 1, fi)
mix_R[:fi] *= np.linspace(0, 1, fi)
mix_L[-fo:] *= np.linspace(1, 0, fo)
mix_R[-fo:] *= np.linspace(1, 0, fo)

stereo = np.stack([mix_L, mix_R], axis=1)
peak = np.max(np.abs(stereo))
if peak > 0:
    stereo = stereo / peak * 0.72

out_path = r'd:\Product Expense and Budget Manager\video-production\music-mix.wav'
sf.write(out_path, stereo, SR, subtype='PCM_16')
print(f'MUSIC_WRITTEN -> {out_path} duration={DURATION}s')
