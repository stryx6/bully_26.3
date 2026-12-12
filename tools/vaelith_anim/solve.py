"""Turns a handful of readable pose numbers (twist, grip, pole direction ...) into bone rotations for one tick.

The right hand is put on the shaft by arm IK, the left hand follows the shaft by arm IK, so the scythe is always held with two hands
and the swing comes from the spine twist instead of the arm yaw. Grip and pole are given in the chest frame (R = to the character's
right, U = up, F = forward) so they turn with the spine.
"""
import math
import numpy as np
from rig import head_hits, D, SHOULDER, HINT, BLADE, SHAFT, PAD, arm_ik, euler_of, euler_matrix, unit

DEFAULTS = dict(
    by=0.0, bz=0.0, bpitch=0.0, byaw=0.0, broll=0.0,          # body: offset up (px), forward (px), rotations
    tw=0.0, lean=0.0, sroll=0.0,                              # spine twist (+ = wind up for the right hand), lean forward, roll
    gR=11.0, gU=3.0, gF=7.0,                                  # right grip on the shaft
    az=-15.0, el=55.0, roll=0.0,                              # pole direction: azimuth from forward toward the right, elevation, wrist roll
    hY=0.0, hP=0.0, hR=0.0,                                   # head
    lw=12.0, rw=-12.0,                                        # wing roots (guard value, same sign convention as the old clips)
    legs=0.0, trail=0.0, knee=0.0,                            # legs: scissor, both swept back, knees bent
    wz=0.0,                                                   # wing flap about the other axis
    stow=0.0,                                                 # 1: the scythe is hidden, park it far away from the head
    free=0.0, lR=-9.0, lU=-4.0, lF=3.0,                       # free=1: the left hand goes where lR, lU, lF say instead of onto the pole
)
GRIP_RIGHT = -6.0   # scythe pixel the right hand holds (the pivot is the old grip, 6 px lower)
SPINE_SPLIT = {'waist': 0.2, 'spine_lower': 0.25, 'spine_mid': 0.25, 'chest': 0.3}
HEAD_SPLIT = {'neck': 0.3, 'neck_upper': 0.25, 'head': 0.45}


def chest_vec(r, u, f):
    """Design coordinates (right, up, forward) to model space."""
    return np.array([-r, -u, -f], float)


def rodrigues(v, axis, deg):
    a = deg * D
    return v * math.cos(a) + np.cross(axis, v) * math.sin(a) + axis * (axis @ v) * (1 - math.cos(a))


def pole_matrix(az, el, roll):
    """Scythe orientation in the chest frame: shaft pointing up along (az, el), blade curling forward, rolled by roll degrees."""
    a, e = az * D, el * D
    d = chest_vec(math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e))
    ref = chest_vec(0, 0, 1)
    b = unit(ref - d * (ref @ d))
    b = rodrigues(b, d, roll)
    x_local, y_local = -b, -d
    return np.column_stack([x_local, y_local, np.cross(x_local, y_local)])


OFFSETS = [np.array([x, y, z], float) for x in (-4, -2, 0, 2, 4) for y in (-4, -2, 0, 2, 4) for z in (-4, -2, 0, 2, 4)]


def left_free(p, hand, s):
    """Left arm between the pole (free = 0) and its own target (free = 1)."""
    free = chest_vec(p['lR'], p['lU'], p['lF'])
    target = free if p['free'] >= 1 else (1 - p['free']) * left_hand(hand, s)[3] + p['free'] * free
    la, lbend, lhand = arm_ik(SHOULDER['left'], target, HINT['left'])
    return la, lbend, lhand, target


def left_hand(hand, s):
    """Left arm to the point of the shaft 6..24 px above the right hand that is closest to the left shoulder."""
    origin = hand - s @ np.array([0.0, GRIP_RIGHT, 0.0])
    best, best_d = None, 1e9
    for y in np.arange(GRIP_RIGHT + 6, GRIP_RIGHT + 24.1, 1.0):
        q = origin + s @ np.array([0.0, y, 0.0])
        d = np.linalg.norm(q - SHOULDER['left'])
        if d < best_d:
            best, best_d = q, d
    la, lbend, lhand = arm_ik(SHOULDER['left'], best, HINT['left'])
    return la, lbend, lhand, best


POLE_POINTS = np.array([(x, y, 0.0) for x, y in BLADE + SHAFT[::2]])
HEAD_PIVOT = np.array([0.0, -7.0, 0.0])  # head pivot in the chest frame


def pole_in_head(hand, s, head_to_chest):
    """The padded head box in head pixels, with the head turned by its neck angles."""
    origin = hand - s @ np.array([0.0, GRIP_RIGHT, 0.0])
    p = (origin + POLE_POINTS @ s.T - HEAD_PIVOT) @ head_to_chest  # rows: R^T * v
    half_w, top, bottom, half_d = 5.5 + PAD, -10.5 - PAD, 0.5 + PAD, 5.5 + PAD
    return bool(np.any((np.abs(p[:, 0]) <= half_w) & (p[:, 1] >= top) & (p[:, 1] <= bottom) & (np.abs(p[:, 2]) <= half_d)))


def grips(nominal, s, head, p):
    """Candidate grips, best first. The pole is held in two hands, so the grip may drift up to 4 px from the asked place where that
    lets both hands reach the shaft; grips that put the pole in the head come last."""
    out = []
    for off in (OFFSETS if p['free'] < 0.5 else OFFSETS[62:63]):
        g = nominal + off
        arm, bend, hand = arm_ik(SHOULDER['right'], g, HINT['right'])
        left = left_free(p, hand, s) if p['free'] > 0 else left_hand(hand, s)
        cost = np.linalg.norm(left[2] - left[3]) + 0.4 * np.linalg.norm(hand - nominal) + (50 if pole_in_head(hand, s, head) else 0)
        out.append((cost, g, arm, bend, hand, left))
    out.sort(key=lambda c: c[0])
    return out


TURNS = ((0, 0), (-12, 0), (12, 0), (0, 12), (0, -12), (-24, 0), (24, 0), (0, 24), (-12, 12), (12, 12))


def pose(p, s, found):
    """Bone values for the pole orientation s held with the grip in found."""
    _, grip, arm, bend, hand, left = found
    la, lbend, lhand, left_point = left
    rot, pos = {}, {}
    pos['body'] = (0.0, p['by'], -p['bz'])
    rot['body'] = (p['bpitch'], p['byaw'], p['broll'])
    for bone, w in SPINE_SPLIT.items():
        rot[bone] = (p.get(f'lean@{bone}', p['lean']) * w, p.get(f'tw@{bone}', p['tw']) * w, p['sroll'] * w)
    for bone, w in HEAD_SPLIT.items():
        rot[bone] = (p.get(f'hP@{bone}', p['hP']) * w, p.get(f'hY@{bone}', p['hY']) * w, p.get(f'hR@{bone}', p['hR']) * w)
    rot['right_arm'] = tuple(arm)
    rot['right_forearm'] = (bend, 0.0, 0.0)
    hand_frame = euler_matrix(arm) @ euler_matrix((bend, 0, 0))
    e = euler_of(hand_frame.T @ s)
    rot['scythe'] = (e[0], e[1], e[2] - 12.0)  # the part already has 12 degrees of rest z
    # shift the scythe so the hand sits GRIP_RIGHT pixels from the pivot on the shaft instead of at the pivot
    pos['scythe'] = tuple(hand_frame.T @ (-(s @ np.array([0.0, GRIP_RIGHT, 0.0]))) - np.array([0.0, 1.5, 0.0]))
    rot['left_arm'] = tuple(la)
    rot['left_forearm'] = (lbend, 0.0, 0.0)
    if p['stow']:
        pos['scythe'] = tuple(np.array(pos['scythe']) + hand_frame.T @ np.array([0.0, 80.0, 0.0]) * p['stow'])  # straight down in the chest frame
    rot['left_wing'] = (0.0, p['lw'], p['wz'])
    rot['right_wing'] = (0.0, p['rw'], -p['wz'])
    rot['left_leg'] = (p['trail'] - p['legs'], 0.0, 0.0)
    rot['right_leg'] = (p['trail'] + p['legs'], 0.0, 0.0)
    rot['left_knee'] = (p['knee'], 0.0, 0.0)
    rot['right_knee'] = (p['knee'], 0.0, 0.0)
    for key, v in p.items():  # r_<bone>_<x|y|z> and p_<bone>_<x|y|z> add to any bone's rotation or position
        if key[:2] in ('r_', 'p_'):
            bone, axis = key[2:].rsplit('_', 1)
            target = rot if key[0] == 'r' else pos
            cur = list(target.get(bone, (0.0, 0.0, 0.0)))
            cur['xyz'.index(axis)] += v
            target[bone] = tuple(cur)
    return rot, pos, (float(np.linalg.norm(hand - chest_vec(p['gR'], p['gU'], p['gF']))), float(np.linalg.norm(lhand - left_point)))


def solve(params, choice=None):
    """Returns (rot, pos, reach error of the right and left hand in px, choice): bone -> degrees / pixels, keyframe deltas on the rest
    pose, y of pos is model y (down). choice = grip drift (3 px values) and pole turn (azimuth, elevation) the solver settled on.
    It is checked against the head with the real bone chain; if the pole touches it the grip is moved and, if that is not enough,
    the pole is turned away a few degrees. Pass a choice back in (the sampler smooths them over time) to skip the search."""
    p = dict(DEFAULTS)
    p.update(params)
    nominal = chest_vec(p['gR'], p['gU'], p['gF'])
    head = euler_matrix((p['hP'], p['hY'], p['hR']))
    if choice is not None:
        s = pole_matrix(p['az'] + choice[3], p['el'] + choice[4], p['roll'])
        g = nominal + np.array(choice[:3])
        arm, bend, hand = arm_ik(SHOULDER['right'], g, HINT['right'])
        return pose(p, s, (0, g, arm, bend, hand, left_free(p, hand, s) if p['free'] > 0 else left_hand(hand, s))) + (choice,)
    first = None
    for daz, dele in TURNS:
        s = pole_matrix(p['az'] + daz, p['el'] + dele, p['roll'])
        for found in grips(nominal, s, head, p)[:8]:
            result = pose(p, s, found) + (np.array([*(found[1] - nominal), daz, dele]),)
            if first is None:
                first = result
            if not head_hits(result[0], result[1]):
                return result
    return first
