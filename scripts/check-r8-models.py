#!/usr/bin/env python3
"""Lists data classes that are converted from/to JSON but that R8 renamed or stripped.

Run from the repo root after a release build (it reads the R8 mapping). Exits 1 when a class
outside KNOWN shows up. It only sees data classes (not enums or plain classes), so a clean run
is not proof. Usage: python3 scripts/check-r8-models.py [mapping.txt]
"""
import collections
import glob
import os
import re
import sys

MAPPING = sys.argv[1] if len(sys.argv) > 1 else "app/build/outputs/mapping/release/mapping.txt"
if not os.path.exists(MAPPING):
    sys.exit("No mapping at %s: build the release first (./gradlew bundleRelease)." % MAPPING)

# Accepted findings, each with the reason. Remove an entry when its class is fixed.
KNOWN = {
    "ArchiveChecksums": "open: .sagas export uses renamed fields",
    "ArchiveManifest": "open: .sagas export uses renamed fields",
    "BackupContainer": "open: database backup uses renamed fields",
    "BackupMetadata": "open: database backup uses renamed fields",
    "ScheduledNotification": "open: pending notifications break across updates",
    "MascotExpression": "open: Remote Config mascot expressions never load",
    "SagaManifest": "open: SOS recovery lists saga backups through it",
    "ReferenceCollection": "reader has no callers",
    "CharacterDetailState": "reader has no callers",
    "CharacterStats": "reader has no callers",
    "Saga": "name collision with the home model",
    "Message": "name collision with the chat model",
    "WidgetSaga": "name collision false positive",
    "LevelBand": "fields carry @SerializedName",
    "LevelCurve": "fields carry @SerializedName",
    "PowerGapBand": "fields carry @SerializedName",
    "ProgressionConfig": "fields carry @SerializedName",
    "NarrativeRules": "fields carry @SerializedName",
}

src=glob.glob('app/src/main/java/**/*.kt',recursive=True)
text={f:open(f).read() for f in src}
kept=re.compile(r'/(data|domain)/model/|/core/ai/model/|/core/ai/prompts/')
decl={}
for f,s in text.items():
    pm=re.search(r'^package (\S+)',s,re.M)
    if not pm: continue
    pkg=pm.group(1)
    for m in re.finditer(r'^\s*(?:(?:private|internal|public)\s+)?data class (\w+)\s*\(',s,re.M):
        decl[m.group(1)]=(pkg,f,kept.search(f) is not None)
# gson entry points
used=collections.defaultdict(set)
pats=[r'(?:getJson|getJsonList|fromJson|fromJsonTo|toObject|generate|generateStreaming|generateContent)\s*<([^>()]*(?:<[^>]*>)?[^>()]*)>',
      r'(\w+)::class\.java', r'TypeToken<([^()]*)>\(\)']
for f,s in text.items():
    gsonish = 'Gson' in s or 'getJson' in s or 'fromJson' in s or 'generate<' in s or 'TypeToken' in s or 'toJsonFormat' in s or 'toJson' in s
    if not gsonish: continue
    for p in pats:
        for m in re.finditer(p,s):
            for n in re.findall(r'\b[A-Z]\w+',m.group(1)):
                if n in decl: used[n].add(f.split('sagai/')[-1])
    for m in re.finditer(r'toJson(?:Format\w*)?\((\w+)',s): pass
# transitively: field types of used classes
def fields(n):
    s=text[decl[n][1]]
    i=re.search(r'data class '+n+r'\s*\(',s).end(); d=1;j=i
    while d and j<len(s):
        d+={'(':1,')':-1}.get(s[j],0); j+=1
    return s[i:j]
for n,(p,f,k) in decl.items():
    if k: used.setdefault(n,set()).add('(kept package)') if False else None
q=list(used)+[n for n,v in decl.items() if v[2]]
seen=set(q)
while q:
    n=q.pop()
    for t in re.findall(r':\s*([^=\n]+)',fields(n)):
        for x in re.findall(r'\b[A-Z]\w+',t):
            if x in decl and x not in seen:
                seen.add(x); q.append(x); used[x].add('field of '+n)
# renamed per mapping
renamed={}
cur=None
for line in open(MAPPING):
    m=re.match(r'^(\S+) -> (\S+):$',line)
    if m: cur=m.group(1); renamed[cur]=[m.group(2)!=m.group(1),0]; continue
    m=re.match(r'^    [\w.$\[\]<>]+ ([\w$]+) -> ([\w$]+)$',line)
    if m and cur and m.group(1)!=m.group(2): renamed[cur][1]+=1
new = []
for n in sorted(used):
    pkg, f, k = decl[n]
    if k:
        continue
    r = renamed.get(pkg + "." + n)
    if r is None:
        state = "removed/inlined"
    elif r[1]:
        state = "fields renamed: %d" % r[1]
    elif r[0]:
        state = "class renamed"
    else:
        continue
    note = KNOWN.get(n)
    if not note:
        new.append(n)
    print("%-6s %s | %s | %s | %s" % ("known" if note else "NEW", n, state, f.split("sagai/")[-1], note or sorted(used[n])[:2]))

if new:
    print("\n%d new: move the class under a data.model/domain.model package (or add a keep rule)," % len(new))
    print("or add it to KNOWN with the reason it is safe.")
    sys.exit(1)
print("\nNo new findings.")
