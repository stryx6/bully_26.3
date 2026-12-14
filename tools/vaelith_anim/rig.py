"""Forward kinematics, arm IK and the keep-out check for the Fallen Seraph scythe clips.

Model space is the vanilla one: y down, the front is -z, the character's right side is -x. A part's rotation is Rz*Ry*Rx
(same as ModelPart.translateAndRotate), keyframes are added to the rest pose. Lengths are model pixels.
"""
import math
import numpy as np

REST = {  # bone -> (offset from parent, rest rotation in degrees)
    'vaelith': ((0, 24, 0), (0, 0, 0)), 'root': ((0, 0, 0), (0, 0, 0)), 'body': ((0, -27, 0), (0, 0, 0)),
    'waist': ((0, -4, 0), (0, 0, 0)), 'spine_lower': ((0, -.5, 0), (0, 0, 0)), 'spine_mid': ((0, -1.5, 0), (0, 0, 0)),
    'chest': ((0, -2, 0), (0, 0, 0)),
    'right_scapula': ((-3, -5, 1.5), (0, 0, 0)), 'right_shoulder': ((-2, -1, -1.5), (0, 0, 0)), 'right_arm': ((-1.5, 0, 0), (0, 0, 0)),
    'right_forearm': ((0, 7, 0), (0, 0, 0)), 'right_forearm_twist': ((0, 2.5, 0), (0, 0, 0)), 'right_hand': ((0, 2.5, 0), (0, 0, 0)),
    'scythe': ((0, 1.5, 0), (0, 0, 12)),
    'neck': ((0, -6.5, 0), (0, 0, 0)), 'neck_upper': ((0, -.25, 0), (0, 0, 0)), 'head': ((0, -.25, 0), (0, 0, 0)),
}
SPINE = ['vaelith', 'root', 'body', 'waist', 'spine_lower', 'spine_mid', 'chest']
ARM_R = SPINE + ['right_scapula', 'right_shoulder', 'right_arm', 'right_forearm', 'right_forearm_twist', 'right_hand', 'scythe']
HEAD = SPINE + ['neck', 'neck_upper', 'head']

# the scythe in scythe pixels: blade outline and shaft (the blade tip is the scythe_tip locator)
BLADE = [(4.4, -22.2), (1.5, -22.2), (-3, -22.5), (-8, -22.3), (-12, -21.3), (-16, -20), (-20, -18.3), (-24, -16), (-26.3, -14.7)]
SHAFT = [(0, y) for y in range(-24, 19)]
PAD = 2.2  # the test uses 1.5; the extra covers the keys dropped when the clip is thinned out
HEAD_BOX = (5.5 + PAD, -10.5 - PAD, 0.5 + PAD, 5.5 + PAD)  # half width, top, bottom, half depth in head pixels

D = math.pi / 180


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler_matrix(deg):
    return rz(deg[2] * D) @ ry(deg[1] * D) @ rx(deg[0] * D)


def euler_of(m):
    """Degrees x, y, z of a matrix built as Rz*Ry*Rx."""
    y = -math.asin(max(-1.0, min(1.0, m[2, 0])))
    if abs(m[2, 0]) > 0.99999:  # gimbal: put the rest into z
        return np.array([0.0, y / D, math.atan2(-m[0, 1], m[1, 1]) / D])
    return np.array([math.atan2(m[2, 1], m[2, 2]) / D, y / D, math.atan2(m[1, 0], m[0, 0]) / D])


def frame(chain, rot, pos):
    """4x4 matrix of the last bone of chain. rot and pos map bone -> keyframe delta (degrees, pixels) on top of the rest pose."""
    m = np.eye(4)
    for bone in chain:
        off, rest = REST[bone]
        r = np.array(rest, float) + np.array(rot.get(bone, (0, 0, 0)), float)
        t = np.eye(4)
        t[:3, :3] = euler_matrix(r)
        t[:3, 3] = np.array(off, float) + np.array(pos.get(bone, (0, 0, 0)), float)
        m = m @ t
    return m


def head_hits(rot, pos):
    """True when the scythe blade or shaft is inside the padded head box."""
    s = frame(ARM_R, rot, pos)
    h = np.linalg.inv(frame(HEAD, rot, pos))
    half_w, top, bottom, half_d = HEAD_BOX
    for x, y in BLADE + SHAFT:
        p = (h @ s @ np.array([x, y, 0, 1.0]))[:3]
        if abs(p[0]) <= half_w and top <= p[1] <= bottom and abs(p[2]) <= half_d:
            return True
    return False


def unit(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


def arm_ik(joint, target, hint, upper=7.0, lower=5.0):
    """Two bone arm in the chest frame. Returns (arm euler degrees, forearm x degrees, hand position reached).
    The elbow bends toward hint. The forearm bends about its own x axis, so the forearm direction is (0, cos, -sin) in the arm frame."""
    joint, target = np.array(joint, float), np.array(target, float)
    d = target - joint
    dist = np.linalg.norm(d)
    dist = max(abs(upper - lower) + 0.05, min(dist, upper + lower - 0.05))
    dn = unit(d)
    reach = joint + dn * dist
    p = np.array(hint, float)
    p = unit(p - dn * (p @ dn))
    cos_a = (upper * upper + dist * dist - lower * lower) / (2 * upper * dist)
    a = math.acos(max(-1, min(1, cos_a)))
    elbow = joint + upper * (math.cos(a) * dn + math.sin(a) * p)
    u = unit(elbow - joint)
    f = unit(reach - elbow)
    zf = unit(-(f - u * (f @ u)))
    xf = np.cross(u, zf)
    m = np.column_stack([xf, u, zf])
    bend = -math.degrees(math.acos(max(-1, min(1, float(u @ f)))))  # forward bend = negative x rotation
    return euler_of(m), bend, reach


SHOULDER = {'right': np.array([-6.5, -6.0, 0.0]), 'left': np.array([6.5, -6.0, 0.0])}  # chest frame, arm pivot
HINT = {'right': (-0.5, 0.8, 0.35), 'left': (0.5, 0.8, 0.35)}
