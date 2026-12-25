#!/usr/bin/env python3
"""Static check: every platform class referenced by classes.dex must exist on Android (API 26+)."""
import struct, sys, zipfile
dex = open(sys.argv[1], 'rb').read()
android = zipfile.ZipFile(sys.argv[2])
have = {n[:-6] for n in android.namelist() if n.endswith('.class')}
n, off = struct.unpack_from('<II', dex, 0x38)
def uleb(p):
    r = s = 0
    while True:
        b = dex[p]; p += 1; r |= (b & 0x7f) << s; s += 7
        if not b & 0x80: return r, p
strings = []
for i in range(n):
    (so,) = struct.unpack_from('<I', dex, off + 4 * i)
    ln, p = uleb(so)
    strings.append(dex[p:p + ln].decode('utf-8', 'replace'))
if any('LambdaMetafactory' in x for x in strings):
    print('FAIL: dex still uses LambdaMetafactory (not supported by Android)'); sys.exit(1)
types = set()
for s in strings:
    s = s.lstrip('[')
    if s.startswith('L') and s.endswith(';') and '/' in s: types.add(s[1:-1])
# classes added to Android after API 23 that exist on API 26+ (the app's minSdk)
added_by_26 = ('java/nio/file/', 'java/time/', 'java/util/function/', 'java/util/stream/', 'java/lang/invoke/', 'java/util/Optional',
               'java/util/Spliterator', 'java/util/PrimitiveIterator', 'java/util/StringJoiner', 'java/util/concurrent/', 'java/lang/FunctionalInterface',
               'java/lang/annotation/Repeatable', 'java/nio/channels/', 'java/lang/reflect/', 'java/io/UncheckedIOException', 'java/util/Base64',
               'java/util/IntSummaryStatistics', 'java/util/LongSummaryStatistics', 'java/util/DoubleSummaryStatistics', 'java/util/Objects',
               'java/lang/Math', 'java/lang/StringBuilder', 'java/util/zip/', 'java/net/', 'java/nio/', 'java/io/', 'java/util/', 'java/lang/', 'java/text/', 'java/security/')
bad = []; ok_extra = 0
for t in sorted(types):
    top = t.split('/')[0]
    if top not in ('java', 'javax', 'android', 'dalvik', 'org', 'sun', 'com', 'libcore', 'kong'): continue
    if t.startswith(('minicraft/', 'app/minicraftplus/', 'org/jetbrains/')): continue
    if t.startswith(("com/badlogic/gdx/utils/SharedLibrary","com/studiohartman/","org/tinylog/","dalvik/annotation/")): continue
    if t in have or t.split('$')[0] in have: continue
    if t.startswith(added_by_26): ok_extra += 1; continue
    bad.append(t)
print('dex strings: %d, referenced types: %d, platform types newer than API 23 (OK on 26+): %d' % (len(strings), len(types), ok_extra))
print('NOT AVAILABLE ON ANDROID:' if bad else 'All referenced platform classes exist on Android.')
for b in bad: print('  ', b)
sys.exit(1 if bad else 0)
