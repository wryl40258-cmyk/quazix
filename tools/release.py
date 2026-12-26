#!/usr/bin/env python3
"""Checks the built APK and publishes it as a GitHub release, with the quazix.json file the app reads."""
import json, os, re, shutil, subprocess, sys
apk = sys.argv[1]
repo, run = os.environ['GITHUB_REPOSITORY'], int(os.environ['RUN'])
version = open('VERSION').read().strip()
notes = [l.strip() for l in open('notes.txt', encoding='utf-8') if l.strip()]
if notes[0] != '# version: ' + version:
    sys.exit('::error::notes.txt does not start with "# version: %s"' % version)
notes = notes[1:7]
bt = os.path.join(os.environ['ANDROID_HOME'], 'build-tools', '36.0.0')
badge = subprocess.check_output([bt + '/aapt2', 'dump', 'badging', apk], text=True)
pkg, code, name = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badge).groups()
if (pkg, name) != ('stream.vyroteem.quazix', version):
    sys.exit('::error::wrong APK: %s %s' % (pkg, name))
certs = subprocess.check_output([bt + '/apksigner', 'verify', '--print-certs', apk], text=True)
if 'CN=QUAZIX' not in certs:
    sys.exit('::error::the APK is not signed with the QUAZIX key')
tag = 'v%s-%d' % (version, run)
shutil.copy(apk, 'quazix.apk')
size = os.path.getsize('quazix.apk')
json.dump({'version': version, 'version_code': int(code), 'size': size, 'changelog': '\n'.join(notes),
           'file_url': 'https://github.com/%s/releases/download/%s/quazix.apk' % (repo, tag)}, open('quazix.json', 'w', encoding='utf-8'), ensure_ascii=False)
body = '\n'.join('- ' + n for n in notes) + '\n\nלקוח לא רשמי, מבוסס על הקוד הפתוח של Telegram for Android. GPL v2.'
subprocess.check_call(['gh', 'release', 'create', tag, 'quazix.apk', 'quazix.json', '--repo', repo, '--target', os.environ['GITHUB_SHA'],
                       '--title', 'QUAZIX %s' % version, '--notes', body, '--latest'])
print('released', tag, code, '%.1f MB' % (size / 1048576))
