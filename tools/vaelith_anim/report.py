import sys
import numpy as np
from solve import solve
from rig import head_hits
from timeline import Timeline

def check(name, tl, step=0.25):
    bad = []
    worst = 0
    t = 0.0
    n = 0
    while t <= tl.length + 1e-6:
        rot, pos, err, _ = solve(tl.params(t))
        n += 1
        worst = max(worst, err[0])
        if head_hits(rot, pos):
            bad.append(round(t, 2))
        t += step
    print(f'{name}: {len(bad)}/{n} frames in the head', bad[:12], 'worst right hand reach error', round(worst, 1))
    return len(bad)

import numpy as np
from rig import frame, ARM_R, SPINE, HEAD
def dump(tl, ticks):
    for t in ticks:
        P = tl.params(t)
        rot, pos, err, _ = solve(P)
        ci = np.linalg.inv(frame(SPINE, rot, pos))
        s = frame(ARM_R, rot, pos)
        hand = (ci @ frame(ARM_R[:-1], rot, pos))[:3, 3]
        tip = (ci @ s @ np.array([-26.3, -14.7, 0, 1]))[:3]
        top = (ci @ s @ np.array([0, -22, 0, 1]))[:3]
        butt = (ci @ s @ np.array([0, 17, 0, 1]))[:3]
        f = lambda v: [round(x, 1) for x in v]
        print(t, 'hand', f(hand), 'top', f(top), 'tip', f(tip), 'butt', f(butt))
