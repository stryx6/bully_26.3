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
        (12, dict(tw=58, lean=6, gR=8, gU=-1, gF=8, az=70, el=30, roll=50, hY=-35, hP=8, by=2, bz=-3, lw=-4.2, rw=4.2), 'io'),
        (15, dict(tw=60), 'lin'),
        (19, dict(tw=-62, lean=12, gR=3, gU=-1, gF=12, az=-35, el=25, roll=-40, hY=30, hP=14, by=-2, bz=5, lw=16.2, rw=-16.2), 'in'),
        (21, dict(tw=-64), 'lin'),
        (27, dict(tw=-78, lean=8, gR=2, gU=-3, gF=11, az=-55, el=-5, roll=-20, hY=25, hP=8, lw=13.8, rw=-13.8), 'out3'),
    ])


def combo_b(start):
    # carries on from A's follow-through, coil 6-14, hold to 17, rising backhand 17-22, contact 22-24, scythe up on the right by 31
    return Timeline(31, [
        (0, start, 'lin'),
        (6, dict(tw=-80, lean=10, by=3, bz=-2, gR=3, gU=-3, gF=10, az=-70, el=-15, roll=-30, hY=22, hP=10, lw=4.2, rw=-4.2), 'io'),
        (14, dict(tw=-90, lean=12, by=4, bz=-3, gR=4, gU=-5, gF=9, az=-85, el=-30, roll=-50, hY=40, hP=10, lw=-4.2, rw=4.2), 'io'),
        (17, dict(tw=-92), 'lin'),
        (22, dict(tw=55, lean=6, by=-3, bz=6, gR=3, gU=2, gF=11, az=25, el=50, roll=40, hY=-30, hP=10, lw=16.8, rw=-16.8), 'in'),
        (24, dict(tw=57), 'lin'),
        (31, dict(tw=30, lean=2, gR=8, gU=1, gF=11, az=50, el=50, roll=10, hY=-15, hP=0, by=0, bz=0, lw=14.4, rw=-14.4), 'out3'),
    ])


def combo_c(start):
    # leap 0-9 (tracking ends 9), chop 12-16 (hit 1), sweep 17-20 (hit 2), spin through to 34, settle to 42
    return Timeline(42, [
        (0, start, 'lin'),
        (5, dict(by=-4, bz=-1, tw=10, lean=-4, gR=7, gU=0, gF=11, az=30, el=60, roll=10, hY=-10, lw=-2.8, rw=2.8), 'io'),
        (9, dict(by=-5, tw=30, lean=-2, gR=8, gU=0, gF=12, az=40, el=62, roll=20, hY=-20, lw=-5.6, rw=5.6), 'io'),
        (12, dict(tw=34, gR=9, gF=12, el=56), 'lin'),
        (16, dict(tw=-15, lean=18, by=3, bz=6, gR=5, gU=1, gF=12, az=15, el=-10, roll=0, hY=0, hP=18, lw=15.6, rw=-15.6), 'in'),
        (17.5, dict(tw=-12), 'lin'),
        (20, dict(tw=-70, lean=10, by=2, bz=4, gR=3, gU=-3, gF=12, az=-45, el=0, roll=-30, hY=30, hP=8), 'in'),
        (23, dict(tw=-75), 'lin'),
        (22.5, dict(byaw=0), 'lin'),
        (33, dict(tw=-110, byaw=-360, lean=6, gR=3, gU=0, gF=11, az=-60, el=5, roll=-20, hY=40, lw=-1.4, rw=1.4), 'io'),
        (34, dict(byaw=0), 'lin'),
        (42, dict(tw=8, lean=3, by=0, bz=0, gR=5, gU=1, gF=11, az=35, el=55, roll=0, hY=-4, hP=0, lw=8.4, rw=-8.4), 'io'),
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


def hit_stagger():
    # 15 ticks (Wroughtnaut hurt: 4 + 2 + 9): the whole body rocks back in 2 ticks and the head whips, the wings throw open and the
    # arms fly, then it rocks forward past upright and settles in two swings
    return Timeline(15, [
        (0, GUARD, 'lin'),
        (2, dict(lean=-30, bpitch=-12, tw=14, hP=-28, hY=-10, by=-2.5, bz=-5, lw=46, rw=-46, wz=-12, gR=8, gU=4, gF=9, az=50, el=50, legs=10, trail=8, knee=14), 'expo'),
        (5, dict(lean=-26, tw=12), 'lin'),
        (9, dict(lean=14, bpitch=6, tw=-4, hP=10, hY=3, by=0.5, bz=2, lw=0, rw=0, wz=0, gR=5, gU=1, gF=11, az=35, el=55, legs=0, trail=0, knee=0), 'io'),
        (12, dict(lean=-5, bpitch=-2, hP=-4, lw=20, rw=-20, bz=-1), 'io'),
        (15, GUARD, 'io'),
    ])


STUNNED = dict(by=6, lean=14, hP=25, hY=-8, gR=4, gU=-3, gF=10, az=15, el=25, roll=0, lw=-6, rw=6, tw=4, bz=0)


def stun_start():
    return Timeline(8, [(0, GUARD, 'lin'), (8, STUNNED, 'out3')])


def stun_loop(t):
    """40 tick loop, breathing at twice the idle amplitude, one twitch around tick 20."""
    w = lambda ph, amp: amp * math.sin((t / 40 + ph) * 2 * math.pi)
    twitch = max(0.0, math.sin(math.pi * (t - 18) / 6)) if 18 <= t <= 24 else 0.0
    p = dict(STUNNED)
    p.update(by=6 + w(0, 0.9), lean=14 + w(0.1, 2.6), hP=25 + w(-0.2, 2.8) - 4 * twitch, hR=5 * twitch, tw=4 + w(0.2, 3.2), lw=-6 + w(0, 3), rw=6 - w(0.05, 3))
    for name in ('tw', 'lean'):
        for bone, lag in (('waist', 3), ('spine_lower', 2), ('spine_mid', 1)):
            p[f'{name}@{bone}'] = p[name]
    return p


def stun_end():
    # rise with a wing snap, then back to the guard
    return Timeline(10, [
        (0, dict(STUNNED, by=6 + 0.9 * math.sin(0), lean=14), 'lin'),
        (5, dict(by=-1, lean=-4, hP=-4, hY=-4, lw=30, rw=-30, gF=11, az=35, el=55), 'out3'),
        (10, GUARD, 'io'),
    ])


def recover(start, length=60, settle_ticks=24):
    """After the combo: settle into the guard, then breathe like the idle for the rest of the clip."""
    back = settle(start, settle_ticks)

    def params(t):
        if t >= settle_ticks:
            return idle(t)
        u = 0.5 - 0.5 * math.cos(math.pi * t / settle_ticks)
        a, b = back.params(t), idle(t)
        return {k: a[k] + (b[k] - a[k]) * u if k in b else a[k] for k in a}
    return params


def probe():
    """Wing direction probe: yaw -40 / 12 / 50, then flap -40 / 40."""
    s = [(0, dict(GUARD, lw=-40, rw=40), 'lin'), (6, dict(lw=-40, rw=40), 'lin')]
    for i, (lw, wz) in enumerate(((12, 0), (50, 0), (12, -40), (12, 40))):
        s += [(8 * (i + 1) + 6, dict(lw=lw, rw=-lw, wz=wz), 'lin')]
        s += [(8 * (i + 1) + 1, dict(lw=lw, rw=-lw, wz=wz), 'lin')]
    return Timeline(48, [(0, dict(GUARD, lw=-40, rw=40, wz=0), 'lin'), (6, dict(lw=-40, rw=40), 'lin')] + [
        (8 * (i + 1) + k, dict(lw=lw, rw=-lw, wz=wz), 'lin') for i, (lw, wz) in enumerate(((12, 0), (50, 0), (12, -40), (12, 40))) for k in (1, 6)])
