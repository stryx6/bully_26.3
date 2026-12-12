"""Samples a clip once per tick, runs the solver and writes the Java animation class (linear keys, one per tick)."""
import os
import numpy as np
from solve import solve
from rig import head_hits

TICK = 0.05
WINGS = (('left', 12.0), ('right', -12.0))  # side, guard value of the wing root
# wing links trail the root: bone, lag in ticks, gain on the root's change from the guard value
LINKS = (('wing_mid', 2, 0.6), ('wing_tip', 4, 0.5), ('wing_tip_end', 6, 0.4))


def sample(params_at, length):
    """params_at(tick) -> pose params. Returns {bone: {'rot': Nx3, 'pos': Nx3}} for ticks 0..length."""
    first = [solve(params_at(t)) for t in range(length + 1)]
    # the grip and pole-turn search picks in steps; smooth what it picked over a few ticks so the arms do not jump between solutions
    choices = np.array([r[3] for r in first])
    padded = np.pad(choices, ((3, 3), (0, 0)), mode='edge')
    smooth = np.stack([np.convolve(padded[:, i], np.array([1, 2, 3, 4, 3, 2, 1]) / 16, mode='valid') for i in range(choices.shape[1])], axis=1)
    rows = []
    for t in range(length + 1):
        for keep in (0.0, 0.25, 0.5, 0.75, 1.0):  # where the smoothed choice puts the pole in the head, lean toward the one the search found
            rot, pos, _, _ = solve(params_at(t), smooth[t] + (choices[t] - smooth[t]) * keep)
            if not head_hits(rot, pos):
                break
        rows.append((rot, pos))
    wings = {side: [rot[f'{side}_wing'][1] for rot, _ in rows] for side, _ in WINGS}
    channels = {}
    for t, (rot, pos) in enumerate(rows):
        for bone, v in rot.items():
            channels.setdefault(bone, {}).setdefault('rot', []).append(v)
        for bone, v in pos.items():
            channels.setdefault(bone, {}).setdefault('pos', []).append(v)
        for side, guard in WINGS:
            for link, lag, gain in LINKS:
                w = wings[side]
                channels.setdefault(f'{side}_{link}', {}).setdefault('rot', []).append((0.0, (w[max(t - lag, 0)] - guard) * gain, 0.0))
    for ch in channels.values():
        if 'rot' in ch:
            ch['rot'] = unwrap(np.array(ch['rot'], float))
        if 'pos' in ch:
            ch['pos'] = np.array(ch['pos'], float)
    return channels


def unwrap(a):
    """Keep every angle close to the previous tick. Near a gimbal flip the same rotation has a second Euler triple
    (x + 180, 180 - y, z + 180); the one closer to the previous tick is used, so linear keys never swing the long way round."""
    out = a.copy()
    for i in range(1, len(out)):
        best = None
        for cand in (out[i], np.array([out[i][0] + 180, 180 - out[i][1], out[i][2] + 180])):
            cand = cand + 360 * np.round((out[i - 1] - cand) / 360)
            d = np.abs(cand - out[i - 1]).sum()
            if best is None or d < best[0]:
                best = (d, cand)
        out[i] = best[1]
    return out


def f(x):
    s = f'{round(float(x), 3):.3f}'.rstrip('0')
    return (s + '0' if s.endswith('.') else s) + 'f'


def keep_ticks(values, tol):
    """Douglas-Peucker over the ticks: drops keys the linear blend of their neighbours reproduces within tol."""
    keep = {0, len(values) - 1}
    todo = [(0, len(values) - 1)]
    while todo:
        a, b = todo.pop()
        worst, at = 0.0, None
        for i in range(a + 1, b):
            u = (i - a) / (b - a)
            err = np.abs(values[i] - (values[a] + (values[b] - values[a]) * u)).max()
            if err > worst:
                worst, at = err, i
        if at is not None and worst > tol:
            keep.add(at)
            todo += [(a, at), (at, b)]
    return sorted(keep)


def channel_java(bone, kind, values):
    flat = np.abs(values - values[0]).max() < 0.005
    if flat and np.abs(values[0]).max() < 0.005:
        return None
    ticks = [0, len(values) - 1] if flat else keep_ticks(values, 0.15 if kind == 'rot' else 0.06)
    fn, target = ('degreeVec', 'ROTATION') if kind == 'rot' else ('posVec', 'POSITION')
    keys = []
    for i in ticks:
        v = values[i]
        if kind == 'pos':
            v = (v[0], -v[1], v[2])  # posVec flips y
        keys.append(f'\t\t\tnew Keyframe({f(i * TICK)}, KeyframeAnimations.{fn}({f(v[0])}, {f(v[1])}, {f(v[2])}), AnimationChannel.Interpolations.LINEAR)')
    return f'\t\t.addAnimation("{bone}", new AnimationChannel(AnimationChannel.Targets.{target},\n' + ',\n'.join(keys) + '))\n'


def clip_java(length, channels, loop=False):
    out = f'\tpublic static final AnimationDefinition CLIP = AnimationDefinition.Builder.withLength({f(length * TICK)})' + ('.looping()' if loop else '') + '\n'
    for bone in sorted(channels):
        for kind in ('rot', 'pos'):
            if kind in channels[bone]:
                java = channel_java(bone, kind, channels[bone][kind])
                if java:
                    out += java
    return out + '\t\t.build();\n'


def write_classes(directory, clips):
    """clips: list of (ClassSuffix, length in ticks, params_at, loop). One class per clip, the static initializer of one class is limited to 64 KB."""
    for name, n, params, loop in clips:
        src = ('package net.kraftattacke.bully.client.anim;\n\n'
               '// GENERATED by tools/vaelith_anim/build_clips.py (strike poses solved per tick). Do not edit by hand.\n'
               'import net.minecraft.client.animation.AnimationChannel;\nimport net.minecraft.client.animation.AnimationDefinition;\n'
               'import net.minecraft.client.animation.Keyframe;\nimport net.minecraft.client.animation.KeyframeAnimations;\n\n'
               f'public class Vaelith{name}_Animation {{\n' + clip_java(n, sample(params, n), loop) + '}\n')
        with open(os.path.join(directory, f'Vaelith{name}_Animation.java'), 'w', encoding='utf8', newline='\n') as fh:
            fh.write(src)
