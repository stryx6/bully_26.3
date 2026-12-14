"""python tools/vaelith_anim/build_clips.py [--check]: writes one Java class per clip plus VaelithAnimations, or only prints the head keep-out numbers."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import clips
import clips2 as c2
from emit import write_classes
from report import check

A = clips.combo_a()
B = clips.combo_b(clips.last(A))
C = clips.combo_c(clips.last(B))
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'client', 'java', 'net', 'kraftattacke', 'bully', 'client', 'anim')

# (clip name in the game, class suffix, length in ticks, params per tick, loops)
CLIPS = [
    ('combo_a', 'ComboA', 27, A.params, False),
    ('combo_a_end', 'ComboAEnd', 14, clips.settle(clips.last(A), 14).params, False),
    ('combo_b', 'ComboB', 31, B.params, False),
    ('combo_b_end', 'ComboBEnd', 16, clips.settle(clips.last(B), 16).params, False),
    ('combo_c', 'ComboC', 42, C.params, False),
    ('combo_recover', 'ComboRecover', 60, clips.recover(clips.last(C)), False),
    ('idle_scythe', 'IdleScythe', 80, clips.idle, True),
    ('hit_stagger', 'HitStagger', 15, clips.hit_stagger().params, False),
    ('stun_start', 'StunStart', 8, clips.stun_start().params, False),
    ('stun_loop', 'StunLoop', 40, clips.stun_loop, True),
    ('stun_end', 'StunEnd', 10, clips.stun_end().params, False),
    ('idle', 'Idle', 80, c2.idle_bow, True),
    ('weapon_switch', 'WeaponSwitch', 28, c2.weapon_switch().params, False),
    ('weapon_switch_bow', 'WeaponSwitchBow', 28, c2.weapon_switch_bow().params, False),
    ('bow_draw_shoot', 'BowDrawShoot', 64, c2.bow_draw_shoot().params, False),
    ('bow_volley3', 'BowVolley3', 80, c2.bow_volley3().params, False),
    ('bow_fan', 'BowFan', 80, c2.bow_fan().params, False),
    ('bow_charge', 'BowCharge', 84, c2.bow_charge().params, False),
    ('halo_throw', 'HaloThrow', 32, c2.halo_throw().params, False),
    ('halo_laser', 'HaloLaser', 60, c2.halo_laser().params, False),
    ('wing_sweep', 'WingSweep', 32, c2.wing_sweep().params, False),
    ('dash_start', 'DashStart', 10, c2.dash_start().params, False),
    ('dash_loop', 'DashLoop', 8, c2.dash_loop, True),
    ('dash_end', 'DashEnd', 14, c2.dash_end().params, False),
    ('dive_start', 'DiveStart', 24, c2.dive_start().params, False),
    ('dive_fall', 'DiveFall', 8, c2.dive_fall, True),
    ('dive_land', 'DiveLand', 28, c2.dive_land().params, False),
    ('feather_rain_start', 'FeatherRainStart', 20, c2.feather_rain_start().params, False),
    ('feather_rain_loop', 'FeatherRainLoop', 20, c2.feather_rain_loop, True),
    ('feather_rain_end', 'FeatherRainEnd', 20, c2.feather_rain_end().params, False),
    ('feather_wave', 'FeatherWave', 20, c2.feather_wave().params, False),
    ('light_chain', 'LightChain', 52, c2.light_chain().params, False),
    ('blade_circle_start', 'BladeCircleStart', 20, c2.blade_circle_start().params, False),
    ('blade_circle_loop', 'BladeCircleLoop', 20, c2.blade_circle_loop, True),
    ('blade_circle_end', 'BladeCircleEnd', 20, c2.blade_circle_end().params, False),
    ('collapse', 'Collapse', 50, c2.collapse().params, False),
    ('blade_storm', 'BladeStorm', 140, c2.blade_storm().params, False),
    ('scythe_ultimate', 'ScytheUltimate', 200, c2.scythe_ultimate().params, False),
    ('ultimate_sword', 'UltimateSword', 160, c2.ultimate_sword().params, False),
    ('spawn', 'Spawn', 100, c2.spawn().params, False),
    ('phase_transition', 'PhaseTransition', 140, c2.phase_transition().params, False),
    ('death', 'Death', 120, c2.death().params, False),
]
LIST = [(cls, n, params, loop) for _, cls, n, params, loop in CLIPS]


def write_registry():
    lines = ''.join(f'\t\tVaelithModel.ANIMATIONS.put("{name}", Vaelith{cls}_Animation.CLIP);\n' for name, cls, *_ in CLIPS)
    src = ('package net.kraftattacke.bully.client.anim;\n\n// Registers the clips: the generated ones (tools/vaelith_anim/build_clips.py) and the hand made sealed pose.\n'
           'import net.kraftattacke.bully.client.VaelithModel;\n\npublic class VaelithAnimations {\n\tpublic static void register() {\n'
           + lines + '\t\tVaelithModel.ANIMATIONS.put("sealed", VaelithSealed_Animation.SEALED);\n\t}\n}\n')
    with open(os.path.join(OUT, 'VaelithAnimations.java'), 'w', encoding='utf8', newline='\n') as fh:
        fh.write(src)


if __name__ == '__main__':
    only = [a for a in sys.argv[1:] if not a.startswith('--')]
    for name, cls, n, params, _ in CLIPS:
        if only and name not in only:
            continue
        check(name, type('T', (), {'length': n, 'params': staticmethod(params)}))
    if '--check' not in sys.argv:
        write_classes(OUT, [(cls, n, p, l) for name, cls, n, p, l in CLIPS if not only or name in only])
        if not only:
            write_registry()
        print('written')
