"""Stances of the Fallen Seraph scythe clips. Ticks: 20 per second. The hit tick of each combo is the server's (VaelithEntity.comboHit)."""
import math
from timeline import Timeline

GUARD = dict(tw=8, lean=3, gR=5, gU=1, gF=11, az=35, el=55, roll=0, hY=-4, hP=0, hR=0, by=0, bz=0, bpitch=0, byaw=0, broll=0, sroll=0, lw=12, rw=-12, legs=0)


def last(tl):
    """Pose values a clip ends on, to start the next clip there."""
    return {k: v[-1][1] for k, v in tl.tracks.items()}


def combo_a():
    # antic 0-12 (tracking ends 12), hold 12-15, strike 15-19, contact 19-21, follow-through to 27
    return Timeline(27, [
        (0, GUARD, 'lin'),
        (4, dict(bz=-2, lean=5, tw=20, gR=6, gU=1, gF=10, az=45, el=50, roll=20), 'io'),
        (12, dict(tw=58, lean=6, gR=8, gU=-1, gF=8, az=70, el=30, roll=50, hY=-35, hP=8, by=2, bz=-3, lw=-6, rw=6), 'io'),
        (15, dict(tw=60), 'lin'),
        (19, dict(tw=-62, lean=12, gR=3, gU=-1, gF=12, az=-35, el=25, roll=-40, hY=30, hP=14, by=-2, bz=5, lw=26, rw=-26), 'in'),
        (21, dict(tw=-64), 'lin'),
        (27, dict(tw=-78, lean=8, gR=2, gU=-3, gF=11, az=-55, el=-5, roll=-20, hY=25, hP=8, lw=18, rw=-18), 'out3'),
    ])


def combo_b(start):
    # carries on from A's follow-through, coil 6-14, hold to 17, rising backhand 17-22, contact 22-24, scythe up on the right by 31
    return Timeline(31, [
        (0, start, 'lin'),
        (6, dict(tw=-80, lean=10, by=3, bz=-2, gR=3, gU=-3, gF=10, az=-70, el=-15, roll=-30, hY=22, hP=10, lw=6, rw=-6), 'io'),
        (14, dict(tw=-90, lean=12, by=4, bz=-3, gR=4, gU=-5, gF=9, az=-85, el=-30, roll=-50, hY=40, hP=10, lw=-6, rw=6), 'io'),
        (17, dict(tw=-92), 'lin'),
        (22, dict(tw=55, lean=6, by=-3, bz=6, gR=3, gU=2, gF=11, az=25, el=50, roll=40, hY=-30, hP=10, lw=28, rw=-28), 'in'),
        (24, dict(tw=57), 'lin'),
        (31, dict(tw=30, lean=2, gR=8, gU=1, gF=11, az=50, el=50, roll=10, hY=-15, hP=0, by=0, bz=0, lw=20, rw=-20), 'out3'),
    ])


def combo_c(start):
    # leap 0-9 (tracking ends 9), chop 12-16 (hit 1), sweep 17-20 (hit 2), spin through to 34, settle to 42
    return Timeline(42, [
        (0, start, 'lin'),
        (5, dict(by=-4, bz=-1, tw=10, lean=-4, gR=6, gU=1, gF=10, az=30, el=60, roll=10, hY=-10, lw=-4, rw=4), 'io'),
        (9, dict(by=-5, tw=30, lean=-2, gR=7, gU=0, gF=11, az=40, el=62, roll=20, hY=-20, lw=-8, rw=8), 'io'),
        (12, dict(tw=34, gR=8, el=56), 'lin'),
        (16, dict(tw=-15, lean=18, by=3, bz=6, gR=5, gU=1, gF=12, az=15, el=-10, roll=0, hY=0, hP=18, lw=24, rw=-24), 'in'),
        (17.5, dict(tw=-12), 'lin'),
        (20, dict(tw=-70, lean=10, by=2, bz=4, gR=3, gU=-3, gF=12, az=-45, el=0, roll=-30, hY=30, hP=8), 'in'),
        (23, dict(tw=-75), 'lin'),
        (22.5, dict(byaw=0), 'lin'),
        (33, dict(tw=-110, byaw=-360, lean=6, gR=3, gU=0, gF=11, az=-60, el=5, roll=-20, hY=40, lw=-2, rw=2), 'io'),
        (34, dict(byaw=0), 'lin'),
        (42, dict(tw=8, lean=3, by=0, bz=0, gR=5, gU=1, gF=11, az=35, el=55, roll=0, hY=-4, hP=0, lw=12, rw=-12), 'io'),
    ])


def settle(start, length):
    """Back to the guard from wherever the last clip ended."""
    return Timeline(length, [(0, start, 'lin'), (length, GUARD, 'io')])


def idle(t):
    """80 tick loop: breathing through the spine, head drift, shoulders and wings in offset phases."""
    w = lambda ph, amp: amp * math.sin((t / 80 + ph) * 2 * math.pi)
    p = dict(GUARD)
    p.update(by=w(0, 0.45), lean=3 + w(0.1, 1.3), tw=8 + w(0.2, 1.6), hY=-4 + w(-0.15, 3.5), hP=w(-0.2, 1.4),
             gU=1 + w(0.15, 0.5), gF=11 + w(0.25, 0.4), az=35 + w(0.3, 1.5), lw=12 + w(0, 5), rw=-12 - w(0.05, 5))
    for name in ('tw', 'lean'):
        for bone, lag in (('waist', 3), ('spine_lower', 2), ('spine_mid', 1), ('chest', 0)):
            p[f'{name}@{bone}'] = p[name] if lag == 0 else None
    return {k: v for k, v in p.items() if v is not None}
