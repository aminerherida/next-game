"""Fails when a text shown by the game has no translation."""
import glob, re, sys
A = 'app/src/main/kotlin/game/next/app/'; E = 'puzzle-engine/src/commonMain/kotlin/next/engine/'
read = lambda p: open(p, encoding='utf8').read()
rows = [l.split('|') for l in read('app/src/main/assets/words.txt').splitlines() if l]
bad = [r[0] for r in rows if len(r) != 3 or not all(r)]; have = {r[0] for r in rows}
S = r'"((?:[^"\\$]|\\.)*)"'; need = set()
for f in glob.glob(A + '*.kt'):
    t = read(f)
    for m in re.finditer(r'tr\((?:if \([^"]*?\) )?' + S + r'(?: else ' + S + ')?', t): need |= {x for x in m.groups() if x}
    for m in re.finditer(r'val (?:Words8|Hats|Hairs|Clothes|Shoes|Eyes|Levels) = listOf\((.*?)\)\n', t): need |= set(re.findall(S, m[1]))
    for m in re.finditer(r'val Praise = listOf\((.*?)\)\n', t, re.S): need |= set(re.findall(S, m[1]))
    for m in re.finditer(r'Badge\(' + S + ', ' + S, t): need |= set(m.groups())
    for m in re.finditer(r'(?:Problem\.\w+ ->|rooms\.\w+\)|else|(?:true|false) to) ' + S, t): need.update([m[1]] if ' ' in m[1] else [])
    if f.endswith('Circle.kt'):
        for m in re.finditer(r'(?:Reply\.\w+ ->|"(?:report|block|drop)" ->|said = |fault = |\) else)\s*' + S, t): need.update([m[1]] if ' ' in m[1] else [])
        for m in re.finditer(r'for \(t in listOf\((.*?)\)\) Small', t): need |= set(re.findall(S, m[1]))
    for m in re.finditer(r'Triple\(' + S + ', ' + S, t): need |= set(m.groups())
    for m in re.finditer(r'Kind\.\w+ -> ' + S, t): need.add(m[1])
    for m in re.finditer(r'Lesson\("\w+", ' + S, t): need.add(m[1])
need |= {'Adventure', 'Mix', 'Who', 'Color of ?', 'Color of !', 'Hair', 'Hat', 'Eyes', 'Clothes', 'Shoes', 'Clay', 'Candy'}
for m in re.finditer(r'^    [A-Z]+\(' + ', '.join([S] * 3), read(E + 'Model.kt'), re.M): need |= set(m.groups())
for m in re.finditer(r'Kind\.\w+ to ' + S, read(E + 'Generator.kt')): need |= set(m[1].split(','))
missing = sorted(need - have); print(len(need), 'texts,', len(missing), 'without translation', missing, bad); print('unused:', sorted(have - need))
sys.exit(bool(missing or bad))
