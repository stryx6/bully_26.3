"""Stances of every Fallen Seraph clip that is not a scythe combo: bow, halo, wing sweep, flight, rain, circle, ultimates, cinematics.

Lengths and event ticks are the server's (SeraphState lengths, VaelithEntity: ARROW_RELEASE 39, VOLLEY_RELEASE 29/41/53, FAN 27 + 10 steps,
charge release 64, halo throw 18, sweep hit 17, feather wave 9, blade launches 51/63/75/87, nova release 130, judgment impact 45,
phase switch 50 / shock 100, spawn shatter 50 / land 65 / grab 85). Wings: higher lw opens, lower folds, wz negative lifts.
"""
import math
from clips import GUARD
from solve import DEFAULTS
from timeline import Timeline

BASE = dict(DEFAULTS, **GUARD)
# right hand holds the pole upright at the side, left arm hangs: used wherever the scythe is not part of the move
CAST = dict(BASE, free=1, gR=11, gU=-1, gF=5, az=15, el=80, roll=0, lR=-9, lU=-4, lF=3, tw=0, lean=0, hY=0, hP=0)
# bow held low in the left hand, right hand relaxed, scythe hidden
BOWI = dict(CAST, gR=10, gU=-3, gF=3, az=170, el=-60, lR=-6, lU=1, lF=9, stow=1, tw=0, lean=0, hY=0, hP=0)
# arms and legs hanging, scythe at the side: where the cinematics end
NEUTRAL = dict(CAST, gR=10, gU=-3, gF=3, lR=-10, lU=-3, lF=3)


def st(t, ease='io', **kw):
    return (t, kw, ease)


def tl(length, base, *stances):
    return Timeline(length, [(0, base, 'lin')] + list(stances))


def shake(t0, t1, amp=0.7, step=2):
    """Tremble: spine roll flips sign every step ticks."""
    return [st(t, 'lin', sroll=amp * (1 if ((t - t0) // step) % 2 == 0 else -1)) for t in range(t0, t1 + 1, step)] + [st(t1 + 1, 'lin', sroll=0)]


def osc(t, period, amp, phase=0.0):
    return amp * math.sin((t / period + phase) * 2 * math.pi)


# ---- weapon switch (switch at tick 14)
def weapon_switch():
    return tl(28, GUARD,
              st(6, free=0.0, gR=9, gU=6, gF=2, az=170, el=55, lean=-4, tw=-10, lw=10),
              st(13, free=1, lR=-9, lU=-4, lF=3, gR=9, gU=6, gF=2, az=170, el=55, stow=0),
              st(14, 'lin', stow=0), st(15, 'lin', stow=1),
              st(28, free=1, gR=10, gU=-3, gF=3, lR=-6, lU=1, lF=9, lean=0, tw=0, hP=0, lw=12))


def weapon_switch_bow():
    return tl(28, BOWI,
              st(6, gR=8, gU=2, gF=-2, lR=-8, lU=-3, lF=3, lean=-3, tw=-8, hP=-4),
              st(13, 'lin', stow=1), st(14, 'lin', stow=0), st(14.5, 'lin', stow=0, gR=9, gU=7, gF=-2, az=170, el=55),
              st(28, free=0.0, **GUARD))


# ---- bow
def _draw(t_full):
    return dict(gR=5, gU=8, gF=3, lR=-5, lU=5, lF=11.5, tw=-22, hY=10, hP=-2, lean=3, lw=20, rw=-20)


def bow_draw_shoot():
    return tl(64, BOWI,
              st(8, lR=-5, lU=5, lF=11.5, tw=-15, hY=10, lean=3, lw=16, rw=-16),
              st(14, gR=7, gU=5, gF=7),
              st(30, **_draw(30)),
              *[st(t, 'lin', sroll=a) for t, a in ((33, 0.6), (35, -0.6), (37, 0.6), (39, 0))],
              st(42, 'out3', gR=1, gU=8, gF=-4, lU=8, lF=10, tw=-10, lean=-1, lw=26, rw=-26),
              st(52, 'lin', tw=-11),
              st(64, **BOWI))


def bow_volley3():
    s = [st(6, lR=-5, lU=5, lF=11.5, tw=-15, hY=10, lean=3, trail=14, knee=10, lw=8, rw=-8),
         st(14, gR=7, gU=5, gF=7), st(27, **_draw(27)), st(29, 'lin', sroll=0.5)]
    for rel in (29, 41):
        s += [st(rel + 4, 'out3', gR=1, gU=8, gF=-3, lU=7, tw=-12, trail=6, lean=-1),
              st(rel + 7, gR=9, gU=3, gF=-5, lU=6, tw=-14),
              st(rel + 11, **_draw(rel + 11)), st(rel + 12, 'lin', sroll=0.5)]
    s += [st(57, 'out3', gR=0, gU=9, gF=-5, lU=9, lF=10, tw=-6, lean=-4, trail=0, lw=34, rw=-34),
          st(66, 'lin', tw=-7), st(80, **BOWI)]
    return tl(80, BOWI, *s)


def bow_fan():
    s = [st(8, lR=-5, lU=5, lF=11.5, hY=10, lean=3, lw=14, rw=-14, tw=-30), st(17, **dict(_draw(17), tw=-30))]
    shots = [27 + 10 * i for i in range(5)]
    for i, t in enumerate(shots):
        tw = -30 + (t - 17) * 1.5
        s += [st(t, 'lin', tw=tw, lU=5, gR=5), st(t + 2, 'out3', tw=tw + 1, lU=6.5, gR=3.5), st(t + 6, 'io', lU=5, gR=5)]
    s += [st(71, 'out3', gR=0, gU=9, gF=-4, lU=8, tw=26, lw=30, rw=-30), st(80, **BOWI)]
    return tl(80, BOWI, *s)


def bow_charge():
    s = [st(12, lR=-5, lU=5, lF=11.5, hY=8, lw=34, rw=-34, by=-3), st(18, gR=7, gU=5, gF=7),
         st(50, **dict(_draw(50), tw=-20, lw=40, rw=-40, wz=-8, by=-4))]
    s += shake(52, 63, 0.9)
    s += [st(64, 'lin'), st(68, 'out3', gR=0, gU=9, gF=-5, lU=9, lF=10, tw=-6, lean=-5, lw=22, rw=-22, wz=0, by=0),
          st(76, 'lin', tw=-7), st(84, **BOWI)]
    return tl(84, dict(BOWI), *s)


def idle_bow(t):
    w = lambda ph, amp: amp * math.sin((t / 80 + ph) * 2 * math.pi)
    p = dict(BOWI)
    p.update(by=w(0, 0.45), lean=w(0.1, 1.2), tw=w(0.2, 1.4), hY=w(-0.15, 3.0), hP=w(-0.2, 1.2), lU=1 + w(0.1, 0.5), lF=9 + w(0.25, 0.4),
             gU=-3 + w(0.2, 0.4), lw=12 + w(0, 5), rw=-12 - w(0.05, 5))
    return p


# ---- halo
def halo_throw():
    return tl(32, CAST,
              st(12, gR=9, gU=15, gF=0, lR=-9, lU=6, lF=0, tw=10, lean=-4, hP=-8, lw=16),
              st(18, 'in3', gR=8, gU=8, gF=11, tw=-12, lean=10, hP=6, lw=6, rw=-6),
              st(20, 'lin', tw=-14), st(26, 'lin', lean=8, lw=14), st(32, **CAST))


def halo_laser():
    s = [st(14, gR=9, gU=14, gF=2, lR=-9, lU=14, lF=2, lean=-6, hP=-10, by=-4, lw=30, rw=-30),
         st(44, 'lin')]
    s += shake(16, 43, 0.5, 3)
    s += [st(47, 'out3', gU=6, lU=6, lF=8, lean=6, hP=6, by=0, lw=14, rw=-14), st(60, **CAST)]
    return tl(60, dict(CAST), *s)


# ---- wing sweep (hit 17), pole in both hands
def wing_sweep():
    return tl(32, GUARD,
              st(11, tw=40, lean=4, gR=8, gU=0, gF=10, az=60, el=40, hY=-25, lw=44, rw=-44, wz=-10),
              st(13, 'lin', tw=42),
              st(17, 'in3', tw=-34, lean=8, hY=20, bz=3, lw=-30, rw=30, wz=0),
              st(19, 'lin', tw=-36),
              st(32, **GUARD))


# ---- flight
DASHP = dict(CAST, trail=18, knee=10, lw=-22, rw=22, lean=10, hP=-6, az=180, el=-10, gR=10, gU=-4, gF=2, lF=-4, by=-1)


def dash_start():
    return tl(10, GUARD, st(10, free=1, **{k: v for k, v in DASHP.items() if k != 'free'}))


def dash_loop(t):
    p = dict(DASHP)
    p.update(by=-1 + osc(t, 8, 0.6), lw=-22 + osc(t, 8, 3), rw=22 - osc(t, 8, 3), trail=18 + osc(t, 8, 2))
    return p


def dash_end():
    return tl(14, DASHP,
              st(4, 'out3', lean=-10, trail=-6, lw=26, rw=-26, hP=4, bz=-2),
              st(9, lean=-3, lw=14, rw=-14, trail=0, knee=0),
              st(14, **GUARD, free=0))


DIVEP = dict(CAST, bpitch=60, lean=10, hP=20, lR=-9, lU=-8, lF=0, gR=9, gU=-6, gF=0, az=180, el=-60, lw=-40, rw=40, trail=8, knee=4, by=-4)


def dive_start():
    return tl(24, GUARD,
              st(6, 'out3', wz=-35, lw=30, rw=-30, by=-8, lean=-8),
              st(12, 'in', wz=0, lw=-40, rw=40, lean=20, hP=25, bpitch=20, by=-4, free=1, lR=-9, lU=-8, lF=0, gR=9, gU=-6, gF=0, az=180, el=-60),
              st(24, **DIVEP))


def dive_fall(t):
    p = dict(DIVEP)
    p.update(by=-4 + osc(t, 8, 0.4), lw=-40 + osc(t, 8, 2), rw=40 - osc(t, 8, 2))
    return p


def dive_land():
    return tl(28, DIVEP,
              st(2, 'out3', bpitch=5, by=7, knee=25, trail=0, lean=20, hP=15, lw=40, rw=-40),
              st(6, 'lin', by=7.5),
              st(14, by=3, lean=8, knee=10, lw=20, hP=4),
              st(28, **GUARD, free=0))


# ---- rain, wave, chain, circle
RAINP = dict(CAST, by=-6, wz=-35, lw=30, rw=-30, gR=11, gU=12, gF=0, lR=-11, lU=12, lF=0, lean=-6, hP=-8)


def feather_rain_start():
    return tl(20, GUARD, st(6, free=1, gR=12, gU=6, gF=4, lR=-12, lU=6, lF=4, az=15, el=80), st(12, 'out3', **RAINP), st(20, 'lin'))


def feather_rain_loop(t):
    p = dict(RAINP)
    p.update(wz=-20 + osc(t, 20, 15, 0.25), by=-6 + osc(t, 20, 0.8), lw=30 + osc(t, 20, 4), rw=-30 - osc(t, 20, 4))
    return p


def feather_rain_end():
    return tl(20, RAINP, st(10, 'out3', wz=10, lw=8, rw=-8, by=-2, gU=0, lU=-2, lean=2, hP=0), st(20, **GUARD, free=0))


def feather_wave():
    return tl(20, GUARD,
              st(6, lw=-30, rw=30, wz=-20, lean=-5, tw=14, hY=-8),
              st(9, 'in3', lw=46, rw=-46, wz=12, lean=8, tw=-8, hY=6),
              st(14, 'lin', lw=44, rw=-44),
              st(20, **GUARD))


def light_chain():
    return tl(52, GUARD,
              st(10, free=1, gR=11, gU=-1, gF=5, az=15, el=80, lR=-8, lU=-2, lF=4, lean=-4, tw=8, lw=8, rw=-8),
              st(14, 'lin', lean=-5),
              st(18, 'in3', lR=-5, lU=9, lF=12, lean=10, tw=-6, hP=4),
              st(24, 'lin', lF=12.5), st(30, 'lin', lF=12.5),
              st(52, free=0.0, **GUARD))


CIRCP = dict(CAST, by=-8, gR=16, gU=8, gF=2, lR=-16, lU=8, lF=2, az=180, el=40, lw=26, rw=-26)


def blade_circle_start():
    return tl(20, GUARD, st(14, 'out3', **CIRCP), st(20, 'lin'))


def blade_circle_loop(t):
    p = dict(CIRCP)
    p.update(by=-8 + osc(t, 20, 0.8), gF=2 + osc(t, 20, 2), lF=2 - osc(t, 20, 2), lw=26 + osc(t, 20, 4), rw=-26 - osc(t, 20, 4))
    return p


def blade_circle_end():
    return tl(20, dict(CIRCP), st(12, 'out3', by=-1, gR=11, gU=0, lR=-10, lU=-3, lw=14, rw=-14), st(20, **GUARD, free=0))


def collapse():
    s = [st(22, gR=5, gU=-1, gF=8, lR=-5, lU=-1, lF=8, lean=10, hP=10, lw=-40, rw=40, knee=10, by=1),
         st(28, 'in3', gR=16, gU=10, gF=0, lR=-16, lU=10, lF=0, lean=-12, hP=-20, by=-6, lw=50, rw=-50, wz=-15, knee=0),
         st(30, 'lin', by=-6.5)]
    s += shake(31, 39, 0.8)
    s += [st(40, 'out3', by=-3, lean=-4), st(50, **GUARD, free=0)]
    return tl(50, CAST, *s)


def blade_storm():
    s = [st(30, 'out3', gR=12, gU=14, gF=0, lR=-12, lU=14, lF=0, by=-8, lw=44, rw=-44, wz=-10, hP=-10, lean=-6)]
    for i, t in enumerate((51, 63, 75, 87)):
        s += [st(t - 2, 'lin', gF=0, lF=0, lw=44, rw=-44), st(t + 1, 'in3', gF=8, lF=8, gU=10, lU=10, lw=30, rw=-30, lean=-2),
              st(t + 5, 'io', gF=0, lF=0, gU=14, lU=14, lw=44, rw=-44, lean=-6, )]
    s += [st(110, 'lin'), st(140, **dict(GUARD, free=0))]
    return tl(140, dict(CAST), *s)


# ---- ultimates
def scythe_ultimate():
    s = [st(14, free=0.0, gR=6, gU=6, gF=11, az=20, el=60), st(40, 'out3', by=-6, gR=4, gU=12, gF=11, az=0, el=70, lw=30, rw=-30, lean=-4, hP=-6)]
    s += shake(44, 126, 0.7, 4)
    s += [st(60, 'lin', lw=40, rw=-40), st(100, 'lin', lw=34, rw=-34), st(126, 'lin'),
          st(130, 'in3', free=1, gR=15, gU=8, gF=2, lR=-15, lU=8, lF=2, by=-8, hP=-22, lean=-14, lw=50, rw=-50, wz=-18),
          st(142, 'lin', by=-8.5), st(162, 'io', lw=-40, rw=40, wz=10, by=-2, hP=8, lean=10, gR=10, gU=-3, gF=3, lR=-10, lU=-3, lF=3),
          st(200, free=0.0, **GUARD)]
    return tl(200, dict(GUARD), *s)


def ultimate_sword():
    s = [st(16, free=1, gR=10, gU=9, gF=8, lR=-10, lU=9, lF=8, az=15, el=80), st(30, free=1, gR=9, gU=17, gF=1, lR=-9, lU=17, lF=1, lean=-8, hP=-12, by=-5, lw=40, rw=-40, wz=-15)]
    s += shake(31, 44, 0.8, 2)
    s += [st(43, 'in', gR=10, gU=7, gF=9, lR=-10, lU=7, lF=9, lean=14, hP=4),
          st(45, 'in3', gR=6, gU=-2, gF=12, lR=-6, lU=-2, lF=12, lean=30, hP=18, by=4, lw=10, rw=-10, wz=5),
          st(47, 'lin', lean=31),
          st(60, 'out3', by=12, knee=80, lean=26, hP=26, gR=9, gU=-4, gF=6, lR=-9, lU=-4, lF=6, lw=0, rw=0, wz=12),
          st(105, 'lin', lean=27, hP=27), st(125, by=6, knee=40, lean=12, hP=10),
          st(160, free=0.0, **GUARD)]
    return tl(160, GUARD, *s)


# ---- cinematics
CURLED = dict(CAST, stow=1, gR=2, gU=2, gF=7, lR=-2, lU=3, lF=7, lean=24, hP=24, lw=-40, rw=40, knee=40, trail=-10)


def spawn():
    return tl(100, CURLED,
              st(50, 'lin'),
              st(53, 'out3', gR=15, gU=9, gF=0, lR=-15, lU=9, lF=0, lean=-10, hP=-18, lw=50, rw=-50, wz=-20, knee=0, trail=0, by=-4),
              st(62, 'lin', lw=30, wz=-10, by=-5, lean=-4),
              st(67, 'out3', by=7, knee=30, lean=16, hP=12, gR=10, gU=-3, gF=4, lR=-10, lU=-3, lF=4, lw=36, wz=0, hY=0),
              st(78, by=0, knee=5, lean=4, hP=0, lw=14),
              st(85, gR=8, gU=-8, gF=10, lean=14, hP=12),
              st(92, lean=6, hP=4, gR=10, gU=-3, gF=3),
              st(100, **BOWI))


def phase_transition():
    s = [st(12, 'out3', by=10, knee=70, lean=22, hP=20, gR=8, gU=14, gF=4, lR=-8, lU=14, lF=4, lw=-30, rw=30)]
    s += shake(14, 49, 1.0, 3)
    s += [st(75, by=-2, knee=10, lean=0, hP=-6, gR=13, gU=4, gF=2, lR=-13, lU=4, lF=2, lw=30, rw=-30),
          st(95, by=-6, lean=-14, hP=-22, gR=15, gU=10, lR=-15, lU=10, lw=46, rw=-46, wz=-18),
          st(100, 'lin'), st(106, 'lin', lean=-15),
          st(140, **NEUTRAL)]
    return tl(140, NEUTRAL, *s)


def death():
    return tl(120, GUARD,
              st(4, 'expo', free=1, lean=-22, hP=-18, by=-2, lw=40, wz=-10, gR=12, gU=6, gF=2, lR=-12, lU=6, lF=2, az=15, el=80),
              st(20, lean=10, hP=10, by=4, knee=30, lw=10, wz=0, gR=10, gU=-3, gF=4, lR=-10, lU=-3, lF=4),
              st(40, by=11, knee=80, lean=18, hP=20, gU=-6, lU=-6, lw=-10, rw=10),
              st(48, 'lin', az=40, el=10),
              st(70, lean=50, hP=38, by=13, knee=90, gU=-8, lU=-8, lw=-34, rw=34, el=-20),
              st(100, lw=-44, rw=44, wz=25),
              st(120, 'lin'))
