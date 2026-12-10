"""Vérifie qu'une extension trouve dans un jar Geyser tout ce qu'elle appelle (classes, méthodes, champs).
Lit les class files (pool de constantes) : chaque Methodref / Fieldref / InterfaceMethodref et chaque classe citée
vers un paquet du jar cible doit exister (méthode cherchée aussi chez les parents).
Usage : python -I liens.py [--avant <ancien-geyser.jar>] <extension.jar> <geyser.jar> [autre.jar ...]
Une référence faite par une classe de l'extension (this.position, this.getTranslation()...) est suivie jusqu'à
son parent dans Geyser. Avec --avant, signale aussi les méthodes de l'extension qui remplaçaient (override) une
méthode de l'ancien Geyser et ne remplacent plus rien dans le nouveau : elles ne seraient plus jamais appelées."""
import struct, sys, zipfile

def parse(data):
    if data[:4] != b'\xca\xfe\xba\xbe':
        return None
    n = struct.unpack_from('>H', data, 8)[0]
    pool = [None] * n
    i, p = 1, 10
    while i < n:
        tag = data[p]
        if tag == 1:
            ln = struct.unpack_from('>H', data, p + 1)[0]
            pool[i] = ('utf8', data[p + 3:p + 3 + ln].decode('utf-8', 'replace')); p += 3 + ln
        elif tag in (3, 4):
            pool[i] = ('num',); p += 5
        elif tag in (5, 6):
            pool[i] = ('num',); p += 9; i += 1
        elif tag == 7:
            pool[i] = ('class', struct.unpack_from('>H', data, p + 1)[0]); p += 3
        elif tag in (8, 16, 19, 20):
            pool[i] = ('x', struct.unpack_from('>H', data, p + 1)[0]); p += 3
        elif tag in (9, 10, 11):
            c, nt = struct.unpack_from('>HH', data, p + 1)
            pool[i] = ({9: 'field', 10: 'method', 11: 'imethod'}[tag], c, nt); p += 5
        elif tag == 12:
            pool[i] = ('nat',) + struct.unpack_from('>HH', data, p + 1); p += 5
        elif tag == 15:
            pool[i] = ('mh',); p += 4
        elif tag in (17, 18):
            pool[i] = ('dyn',); p += 5
        else:
            raise ValueError('tag %d' % tag)
        i += 1
    u = lambda k: pool[k][1]
    cname = lambda k: u(pool[k][1])
    access, this, sup = struct.unpack_from('>HHH', data, p); p += 6
    ni = struct.unpack_from('>H', data, p)[0]; p += 2
    itf = [cname(struct.unpack_from('>H', data, p + 2 * j)[0]) for j in range(ni)]; p += 2 * ni
    members = {}
    for kind in ('f', 'm'):
        cnt = struct.unpack_from('>H', data, p)[0]; p += 2
        for _ in range(cnt):
            acc, nm, ds, ac = struct.unpack_from('>HHHH', data, p); p += 8
            members[(kind, u(nm), u(ds))] = acc
            for _ in range(ac):
                al = struct.unpack_from('>I', data, p + 2)[0]; p += 6 + al
    refs = set()
    classes = set()
    for e in pool:
        if e and e[0] in ('field', 'method', 'imethod'):
            nat = pool[e[2]]
            refs.add(('f' if e[0] == 'field' else 'm', cname(e[1]), u(nat[1]), u(nat[2])))
        if e and e[0] == 'class':
            classes.add(u(e[1]))
    return {'name': cname(this), 'super': cname(sup) if sup else None, 'itf': itf, 'members': members,
            'refs': refs, 'classes': classes}

def load(jar):
    out = {}
    z = zipfile.ZipFile(jar)
    for n in z.namelist():
        if n.endswith('.class') and not n.startswith('META-INF/versions/'):
            c = parse(z.read(n))
            if c:
                out[c['name']] = c
    return out

args = sys.argv[1:]
avant = None
if args[:1] == ['--avant']:
    avant = load(args[1])
    args = args[2:]
ext = load(args[0])
target = {}
for j in args[1:]:
    target.update(load(j))
old = dict(target)
if avant:
    old.update(avant)
OBJECT = {'equals', 'hashCode', 'toString', 'getClass', 'notify', 'notifyAll', 'wait', 'clone', 'finalize'}
ENUM = {'ordinal', 'name', 'compareTo', 'getDeclaringClass', 'describeConstable'}
pkgs = ('org/geysermc/', 'org/cloudburstmc/', 'net/kyori/', 'it/unimi/', 'io/netty/')

def find(cls, kind, name, desc, seen=None, target=target):
    seen = seen or set()
    if cls in seen:
        return False
    if cls in ext:
        c = ext[cls]
        seen.add(cls)
        if (kind, name, desc) in c['members']:
            return True
        return any(p and find(p, kind, name, desc, seen, target) for p in ([c['super']] if c['super'] else []) + c['itf'])
    if cls not in target:
        # classe hors des jars (JDK...) : seules les méthodes d'Object sont sûres
        return kind == 'm' and (name in OBJECT or (cls == 'java/lang/Enum' and name in ENUM))
    seen.add(cls)
    c = target[cls]
    if (kind, name, desc) in c['members']:
        return True
    for parent in ([c['super']] if c['super'] else []) + c['itf']:
        if parent and find(parent, kind, name, desc, seen, target):
            return True
    return False

def reaches_target(cls, seen=None):
    seen = seen or set()
    if cls in seen or cls not in ext:
        return cls in target
    seen.add(cls)
    c = ext[cls]
    return any(p and reaches_target(p, seen) for p in ([c['super']] if c['super'] else []) + c['itf'])

def parents(c):
    return [p for p in ([c['super']] if c['super'] else []) + c['itf'] if p]

bad = []
if avant:
    for c in ext.values():
        for (kind, name, desc), acc in c['members'].items():
            if kind != 'm' or name.startswith('<') or acc & 0x000A:  # static ou private
                continue
            if any(find(p, 'm', name, desc, None, old) for p in parents(c)) and \
                    not any(find(p, 'm', name, desc) for p in parents(c)):
                bad.append('override perdu : %s.%s%s ne remplace plus rien' % (c['name'], name, desc))
for c in ext.values():
    for cl in c['classes']:
        base = cl.lstrip('[').rstrip(';')
        if base.startswith('L'):
            base = base[1:]
        if base.startswith(pkgs) and base not in target and base not in ext:
            bad.append('classe absente : %s (dans %s)' % (base, c['name']))
    for kind, cls, name, desc in c['refs']:
        if cls.startswith('['):
            continue
        if cls in ext:
            if not reaches_target(cls):
                continue  # classe propre à l'extension (parents JDK seulement)
        elif not cls.startswith(pkgs):
            continue
        elif cls not in target:
            continue  # déjà signalé
        if not find(cls, kind, name, desc):
            bad.append('%s absent : %s.%s%s (dans %s)' % ('champ' if kind == 'f' else 'méthode', cls, name, desc, c['name']))
bad = sorted(set(bad))
print('\n'.join(bad) if bad else 'tout est trouvé')
print(len(bad), 'manque(s)')
