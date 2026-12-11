"""Install the already-downloaded, checksum-verified Google SDK archives inside this project."""
from pathlib import Path
import hashlib
import shutil
import zipfile

root = Path(__file__).resolve().parent
base = root / '.toolchain'
sdk = base / 'sdk'
packages = {
    'platform': ('2c1a80dd4d9f7d0e6dd336ec603d9b5c55a6f576', 'platforms/android-36'),
    'build-tools': ('af059bb67cf7786f45ee0db85e2d24985df1b4b6', 'build-tools/35.0.0'),
    'platform-tools': ('e03e78b1d80b396f1c3358e31251cb31740e1110', 'platform-tools'),
}
for name, (digest, target) in packages.items():
    destination = (sdk / target).resolve()
    if destination.exists():
        print(name, 'already installed at', destination, flush=True)
        continue
    archive = base / 'downloads' / (name + '.zip')
    if name == 'build-tools' and (base / 'downloads/build-tools-fast.zip').exists():
        archive = base / 'downloads/build-tools-fast.zip'
    if hashlib.sha1(archive.read_bytes()).hexdigest() != digest:
        raise SystemExit('Archive checksum mismatch: ' + name)
    staging = base / ('unpack-' + name)
    staging.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive) as source:
        for member in source.namelist():
            resolved = (staging / member).resolve()
            if not resolved.is_relative_to(staging.resolve()):
                raise SystemExit('Unsafe archive member')
        source.extractall(staging)
    folders = [p for p in staging.iterdir() if p.is_dir()]
    if len(folders) != 1:
        raise SystemExit('Unexpected SDK layout: ' + name)
    original = folders[0].resolve()
    if not destination.is_relative_to(root) or not original.is_relative_to(root):
        raise SystemExit('SDK target outside workspace')
    destination.parent.mkdir(parents=True, exist_ok=True)
    if not destination.exists():
        shutil.move(str(original), str(destination))
    print(name, 'installed at', destination)
(root / 'local.properties').write_text('sdk.dir=' + sdk.as_posix().replace(':', '\\:') + '\n', encoding='utf-8')
