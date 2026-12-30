#!/usr/bin/env python3
"""Host only: puts native/NemWifiAp.java into files/porter/delta/PhoneProjection.delta. Needs a JDK, d8 and baksmali.

The new classes (N blocks) and what they refer to (R lines) are made again; the edits to stock methods (C to E) and the
stock classes they need (D) stay. `build.py --check` only says whether the delta is the one this source makes.
"""
import re, subprocess, sys, tempfile
from pathlib import Path

N = Path(__file__).resolve().parent
DELTA = N.parent / 'files/porter/delta/PhoneProjection.delta'
P = 'com/daudio/app/phoneprojection/wireless/service/'


def run(*a):
    subprocess.run([str(x) for x in a], check=True)


with tempfile.TemporaryDirectory() as w:
    w = Path(w)
    run('javac', '--release', '8', '-nowarn', '-Xlint:-options', '-d', w / 'cls', N / 'NemWifiAp.java', *(N / 'tests/fake').rglob('*.java'))
    (w / 'dex').mkdir()
    run('d8', '--release', '--min-api', '17', '--classpath', w / 'cls', '--output', w / 'dex', *sorted((w / 'cls' / P).glob('NemWifiAp*.class')))
    run('baksmali', 'd', '-a', '17', '-o', w / 'smali', w / 'dex/classes.dex')
    own = {f.name: f.read_text() for f in sorted((w / 'smali' / P).glob('*.smali'))}
old = DELTA.read_text()
edits = old[re.search(r'^C ', old, re.M).start():re.search(r'^R ', old, re.M).start()]
new = ''.join('N L%s; %s %d\n%s\n' % (P + n[:-6], P + n, t.count('\n') + 1, t) for n, t in own.items())
refs = set(re.findall(r'^    [a-z][^"\n]*[ ,](L[\w/$]+;)->([\w<>$]+(?:\([^)\n]*\)\S+|:\S+))', ''.join(own.values()), re.M))
refs |= set(re.findall(r'^invoke\S* .*(L[\w/$]+;)->(\S+)$', edits, re.M))
new += edits + '\n'.join(sorted('R %s %s' % r for r in refs)) + '\n'
if '--check' in sys.argv:
    print('same' if new == old else 'different')
    sys.exit(new != old)
DELTA.write_text(new)
print('wrote %s (%d classes, %d references)' % (DELTA.name, len(own), len(refs)))
