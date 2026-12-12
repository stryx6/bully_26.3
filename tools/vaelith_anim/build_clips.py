"""python tools/vaelith_anim/build_clips.py [--check]: writes VaelithStrike_Animation.java, or only prints the head keep-out numbers."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import clips
from emit import write_classes
from report import check

A = clips.combo_a()
B = clips.combo_b(clips.last(A))
C = clips.combo_c(clips.last(B))
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'client', 'java', 'net', 'kraftattacke', 'bully', 'client', 'anim')

LIST = [
    ('ComboA', 27, A.params, False),
    ('ComboAEnd', 14, clips.settle(clips.last(A), 14).params, False),
    ('ComboB', 31, B.params, False),
    ('ComboBEnd', 16, clips.settle(clips.last(B), 16).params, False),
    ('ComboC', 42, C.params, False),
    ('ComboRecover', 60, clips.settle(clips.last(C), 24).params, False),
    ('IdleScythe', 80, clips.idle, True),
    ('HitStagger', 15, clips.hit_stagger().params, False),
    ('StunStart', 8, clips.stun_start().params, False),
    ('StunLoop', 40, clips.stun_loop, True),
    ('StunEnd', 10, clips.stun_end().params, False),
]
if __name__ == '__main__':
    for name, n, params, _ in LIST:
        check(name, type('T', (), {'length': n, 'params': staticmethod(params)}))
    if '--check' not in sys.argv:
        write_classes(OUT, LIST)
        print('written', OUT)
