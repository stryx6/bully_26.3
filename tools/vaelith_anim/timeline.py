"""Pose numbers over time: key stances with an easing per segment, sampled once per tick.

A stance is (tick, {param: value}, ease). The ease belongs to the segment that ends at that stance (so the strike stance carries the
'in' ease and the follow-through stance the 'out' ease). Params not named in a stance keep their value. Spine, head and body params
are sampled at a different time per bone so the motion runs from the root to the tip (a lead of 3 means the bone is 3 ticks ahead).
"""
import math

EASE = {
    'lin': lambda u: u,
    'io': lambda u: 0.5 - 0.5 * math.cos(math.pi * u),
    'in': lambda u: u * u,
    'in3': lambda u: u ** 3,
    'out': lambda u: 1 - (1 - u) ** 2,
    'out3': lambda u: 1 - (1 - u) ** 3,
    'expo': lambda u: 1 - 2 ** (-9 * u) if u < 1 else 1.0,
}

# per bone sampling lead in ticks for the params spread over a chain
LEAD = {
    'tw': {'waist': 3, 'spine_lower': 2, 'spine_mid': 1, 'chest': 0},
    'lean': {'waist': 3, 'spine_lower': 2, 'spine_mid': 1, 'chest': 0},
    'hY': {'neck': -1, 'neck_upper': -2, 'head': -3},   # head turns after the neck
    'hP': {'neck': -1, 'neck_upper': -2, 'head': -3},
    'hR': {'neck': -1, 'neck_upper': -2, 'head': -3},
}
BODY_LEAD = 3  # body offset and rotation run ahead of the chest


class Timeline:
    def __init__(self, length, stances):
        self.length = length
        self.tracks = {}
        for tick, values, ease in stances:
            for name, v in values.items():
                self.tracks.setdefault(name, []).append((tick, v, ease))
        for keys in self.tracks.values():
            keys.sort(key=lambda k: k[0])

    def value(self, name, t):
        keys = self.tracks[name]
        if t <= keys[0][0]:
            return keys[0][1]
        for (t0, v0, _), (t1, v1, ease) in zip(keys, keys[1:]):
            if t <= t1:
                return v0 + (v1 - v0) * EASE[ease]((t - t0) / (t1 - t0))
        return keys[-1][1]

    def params(self, tick):
        out = {}
        for name in self.tracks:
            lead = BODY_LEAD if name in ('by', 'bz', 'bpitch', 'byaw', 'broll') else 0
            out[name] = self.value(name, tick + lead)
            for bone, ahead in LEAD.get(name, {}).items():
                out[f'{name}@{bone}'] = self.value(name, tick + ahead)
        return out
