"""Package portable source and the tested debug APK; never include raw/cache/admin files."""
from pathlib import Path
import argparse
import hashlib
import json
import shutil
import subprocess
import zipfile

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--include-client-config', action='store_true',
                    help='Include the public Android Firebase client config, never administrator credentials')
args = parser.parse_args()
output = root / 'dist'
output.mkdir(exist_ok=True)
names = subprocess.check_output(
    ['git', 'ls-files', '-z', '--cached', '--others', '--exclude-standard'], cwd=root
).decode('utf-8').split('\0')
excluded_parts = {'raw', 'node_modules', 'build', 'tmp', 'dist', '.git'}
# Git may track raw course material and the public Firebase client config.
# Distribution contents remain independent of the repository sharing policy.
names = [n for n in names if n and (root / n).is_file()
         and not excluded_parts.intersection(Path(n).parts)
         and n != 'app/google-services.json']
if args.include_client_config:
    config = root / 'app/google-services.json'
    data = json.loads(config.read_text(encoding='utf-8'))
    assert any(c['client_info']['android_client_info']['package_name'] ==
               'edu.xjtlu.csi301.fogmap' for c in data['client'])
    names.append('app/google-services.json')
archive = output / 'FogMap-source.zip'
with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as target:
    for name in sorted(set(names)):
        assert not excluded_parts.intersection(Path(name).parts), name
        target.write(root / name, 'FogMap/' + name)
apk = output / 'FogMap-debug.apk'
shutil.copy2(root / 'app/build/outputs/apk/debug/app-debug.apk', apk)
summary = {p.name: {'bytes': p.stat().st_size,
                   'sha256': hashlib.sha256(p.read_bytes()).hexdigest()}
           for p in [archive, apk]}
summary['clientConfigIncluded'] = args.include_client_config
(output / 'SHA256.json').write_text(json.dumps(summary, indent=2) + '\n', encoding='utf-8')
print(json.dumps(summary, indent=2))
