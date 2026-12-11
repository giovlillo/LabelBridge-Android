"""Build an offline documentation book and release inventory using only Python stdlib.

Reads public distribution artifacts; never copies private keys or shipment captures.
Does not build, modify, install or send print jobs to the Android application.
"""
from pathlib import Path
import hashlib
import html
import json
import re
import shutil
import unicodedata
import zipfile

HERE = Path(__file__).resolve().parent
WORKSPACE = HERE.parent
DIST = WORKSPACE / 'dist'
VERSION = '1.5.0'
REVISION = '2026-12-11'
DOCS = [
    ('README.md', 'indice', 'Indice e stato'),
    ('MANUALE_TECNICO.md', 'manuale', 'Manuale tecnico'),
    ('CHANGELOG.md', 'changelog', 'Changelog completo'),
    ('GUIDA_OPERATIVA.md', 'guida', 'Guida operativa'),
]


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def write_json(path, data):
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def release_inventory():
    releases, previous = [], {}
    for archive in sorted(DIST.glob('LabelBridge-*-sorgenti.zip')):
        with zipfile.ZipFile(archive) as source:
            files = {name: source.read(name) for name in source.namelist() if not name.endswith('/')}
        gradle = files['LabelBridge/app/build.gradle'].decode('utf-8')
        version = re.search(r"versionName '([^']+)'", gradle).group(1)
        code = int(re.search(r'versionCode\s+(\d+)', gradle).group(1))
        apk = DIST / f'LabelBridge-{version}.apk'
        changes = {'added': [], 'modified': [], 'removed': []}
        if previous:
            for name in sorted(files.keys() | previous.keys()):
                if files.get(name) == previous.get(name):
                    continue
                key = 'added' if name not in previous else 'removed' if name not in files else 'modified'
                changes[key].append(name.removeprefix('LabelBridge/'))
        else:
            changes['added'] = [name.removeprefix('LabelBridge/') for name in sorted(files)]
        releases.append({
            'version': version, 'version_code': code,
            'source_file_count': len(files),
            'apk': {'file': apk.name, 'sha256': digest(apk), 'bytes': apk.stat().st_size},
            'sources': {'file': archive.name, 'sha256': digest(archive), 'bytes': archive.stat().st_size},
            'source_changes_from_previous_release': changes,
        })
        previous = files
    if [(r['version'], r['version_code']) for r in releases] != [
        ('1.0.0', 1), ('1.1.0', 2), ('1.2.0', 3), ('1.2.1', 4),
        ('1.3.0', 5), ('1.3.1', 6), ('1.3.2', 7), ('1.4.0', 8), ('1.5.0', 9),
    ]:
        raise ValueError('Unexpected release history; review documentation before publishing')
    current = json.loads((DIST / 'VERIFICHE.json').read_text(encoding='utf-8'))
    if current['version'] != VERSION or current['apk_sha256'] != releases[-1]['apk']['sha256']:
        raise ValueError('Current release verification and artifact do not match')
    if current['source_sha256'] != releases[-1]['sources']['sha256']:
        raise ValueError('Current source archive hash mismatch')
    return {
        'documentation_revision': REVISION,
        'application_version': VERSION,
        'historical_release_dates': 'Not inferred from filesystem timestamps',
        'apk_signing_certificate_sha256': '33cb3db220631b7bf68735a9f10964d18085fe04eeac47d0f5bdca0b796e7ae6',
        'releases': releases,
    }


ANCHORS = {name: '#' + anchor for name, anchor, _ in DOCS}


def inline(value):
    snippets = []

    def code(match):
        snippets.append('<code>' + html.escape(match.group(1)) + '</code>')
        return '\x00' + str(len(snippets) - 1) + '\x00'

    value = re.sub(r'`([^`]+)`', code, value)
    value = html.escape(value)

    def link(match):
        label, target = match.groups()
        target = html.unescape(target)
        if target in ANCHORS:
            target = ANCHORS[target]
        if not target.startswith(('https://', '#')) and (':' in target or '/' in target):
            raise ValueError('Unexpected link target: ' + target)
        return '<a href="' + html.escape(target, quote=True) + '">' + label + '</a>'

    value = re.sub(r'\[([^\]]+)\]\(([^)]+)\)', link, value)
    value = re.sub(r'\*\*(.+?)\*\*', r'<strong>\1</strong>', value)
    return re.sub(r'\x00(\d+)\x00', lambda m: snippets[int(m.group(1))], value)


def slug(value):
    value = unicodedata.normalize('NFKD', value).encode('ascii', 'ignore').decode().lower()
    return re.sub(r'[^a-z0-9]+', '-', value).strip('-')


def markdown(source, prefix):
    """Render the Markdown subset used by these documents, with escaped HTML."""
    lines = source.splitlines()
    out, paragraph = [], []
    list_kind = None
    i = 0

    def flush():
        if paragraph:
            out.append('<p>' + inline(' '.join(paragraph)) + '</p>')
            paragraph.clear()

    def close_list():
        nonlocal list_kind
        if list_kind:
            out.append('</' + list_kind + '>')
            list_kind = None

    while i < len(lines):
        line = lines[i]
        if line.startswith('```'):
            flush(); close_list(); block = []; i += 1
            while i < len(lines) and not lines[i].startswith('```'):
                block.append(lines[i]); i += 1
            if i == len(lines):
                raise ValueError('Unclosed code fence')
            out.append('<pre><code>' + html.escape('\n'.join(block)) + '</code></pre>')
        elif line.startswith('|') and i + 1 < len(lines) and re.fullmatch(r'[|\s:-]+', lines[i + 1]):
            flush(); close_list()
            cells = lambda row: [cell.strip() for cell in row.strip().strip('|').split('|')]
            headers = cells(line)
            out.append('<div class="table-wrap"><table><thead><tr>' + ''.join('<th scope="col">' + inline(c) + '</th>' for c in headers) + '</tr></thead><tbody>')
            i += 2
            while i < len(lines) and lines[i].startswith('|'):
                row = cells(lines[i])
                if len(row) != len(headers):
                    raise ValueError('Table column mismatch: ' + lines[i])
                out.append('<tr>' + ''.join('<td>' + inline(c) + '</td>' for c in row) + '</tr>')
                i += 1
            out.append('</tbody></table></div>'); continue
        elif re.match(r'^#{1,6} ', line):
            flush(); close_list()
            marks, title = line.split(' ', 1)
            level = min(6, len(marks) + 1)
            out.append(f'<h{level} id="{prefix}-{slug(title)}">' + inline(title) + f'</h{level}>')
        elif re.match(r'^(?:- |\d+\. )', line):
            flush()
            kind = 'ul' if line.startswith('- ') else 'ol'
            if kind != list_kind:
                close_list(); out.append('<' + kind + '>'); list_kind = kind
            out.append('<li>' + inline(re.sub(r'^(?:- |\d+\. )', '', line)) + '</li>')
        elif not line.strip():
            flush(); close_list()
        else:
            close_list(); paragraph.append(line)
        i += 1
    flush(); close_list()
    return '\n'.join(out)


def build_html():
    nav = ''.join('<a href="#' + anchor + '">' + label + '</a>' for _, anchor, label in DOCS)
    sections = []
    for name, anchor, label in DOCS:
        sections.append('<section id="' + anchor + '" aria-label="' + label + '">' + markdown((HERE / name).read_text(encoding='utf-8'), anchor) + '</section>')
    return '''<!doctype html>
<html lang="it"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>LabelBridge 1.5.0 — Documentazione tecnica e changelog</title>
<style>
:root{font-family:system-ui,-apple-system,Segoe UI,sans-serif;color:#20313c;background:#f2f5f7;line-height:1.65}
body{margin:0}header{background:#123c4d;color:#fff;padding:42px max(24px,calc((100vw - 1100px)/2))}
h1{font-size:2rem;line-height:1.2;margin:0 0 12px}header p{margin:6px 0;color:#d5e4eb}.tag{font-size:.8rem;text-transform:uppercase;letter-spacing:.12em}
nav{position:sticky;top:0;display:flex;flex-wrap:wrap;gap:8px;background:#fff;border-bottom:1px solid #d9e1e6;padding:12px max(24px,calc((100vw - 1100px)/2));z-index:1}
nav a{padding:6px 10px;background:#eef4f6;border-radius:5px;white-space:nowrap}a{color:#076b87;text-underline-offset:3px}
main{max-width:1100px;margin:28px auto;padding:0 20px}section{background:#fff;border:1px solid #dbe4e8;border-radius:8px;padding:28px;margin:26px 0;scroll-margin-top:110px}
h2{color:#123c4d;font-size:1.65rem;line-height:1.3}h3{border-bottom:1px solid #dbe4e8;padding-bottom:8px;margin-top:34px;font-size:1.25rem;scroll-margin-top:110px}h4{font-size:1.05rem;margin-top:24px}
code{font-family:Consolas,monospace;font-size:.88em;overflow-wrap:anywhere;background:#edf3f6;padding:2px 4px;border-radius:3px}pre{overflow-x:auto;background:#edf3f6;padding:18px;border-left:3px solid #087a91}pre code{white-space:pre;padding:0}
.table-wrap{overflow-x:auto}table{width:100%;border-collapse:collapse;font-size:.92rem}th,td{text-align:left;vertical-align:top;border-bottom:1px solid #dbe4e8;padding:10px 12px}th{background:#edf3f6;color:#123c4d}tr:nth-child(even) td{background:#fafcfd}
li{margin:6px 0}footer{max-width:1100px;padding:15px 20px 40px;margin:auto;color:#526977}button{font:inherit;border:1px solid #a7bdc8;padding:7px 12px;border-radius:4px;background:#fff;color:#123c4d;cursor:pointer}
@media(max-width:640px){section{padding:16px}header{padding:28px 20px}nav{padding:10px 16px}h1{font-size:1.6rem}}
@media print{:root{background:white;color:black;font-size:10pt}nav,button{display:none}header{background:white;color:black;padding:0}header p{color:black}main{max-width:none;padding:0}section{border:0;padding:0;break-before:page}section:first-child{break-before:auto}h2,h3,h4{break-after:avoid}tr,pre{break-inside:avoid}a{color:inherit}pre{white-space:pre-wrap}.table-wrap{overflow:visible}footer{padding:0}}
</style></head><body><header><div class="tag">Manuale di progetto</div><h1>LabelBridge</h1><p>Autore: Giovanni Lillo</p>
<p>Architettura, funzionamento, guida operativa e cronologia completa</p><p>App 1.5.0 · Documentazione dell'11 dicembre 2026</p>
<p>Nomi reali delle stampanti di rete e scelta A4 Android · Browser esterno: segnalazione da accertare</p></header><nav>''' + nav + '''<button type="button" onclick="window.print()">Stampa / salva in PDF</button></nav><main>''' + '\n'.join(sections) + '''</main><footer>Documento autonomo consultabile offline. Registro degli artefatti: <a href="STORICO_RELEASE.json">STORICO_RELEASE.json</a>. Non contiene dati delle spedizioni o chiavi private.</footer></body></html>'''


def verify_html(book):
    from html.parser import HTMLParser

    class Check(HTMLParser):
        def __init__(self):
            super().__init__(convert_charrefs=True)
            self.ids, self.links, self.stack = [], [], []

        def handle_starttag(self, tag, attrs):
            attrs = dict(attrs)
            if 'id' in attrs:
                self.ids.append(attrs['id'])
            if tag == 'a':
                self.links.append(attrs.get('href', ''))
            if tag not in {'meta', 'br', 'hr', 'img', 'link', 'input'}:
                self.stack.append(tag)

        def handle_endtag(self, tag):
            if not self.stack or self.stack.pop() != tag:
                raise ValueError('Unbalanced HTML element: ' + tag)

    check = Check(); check.feed(book); check.close()
    if check.stack or len(check.ids) != len(set(check.ids)):
        raise ValueError('Unclosed tags or duplicate HTML anchors')
    for link in check.links:
        if link.startswith('#'):
            if link[1:] not in check.ids:
                raise ValueError('Broken internal anchor: ' + link)
        elif not link.startswith('https://') and not (HERE / link).is_file():
            raise ValueError('Broken local document link: ' + link)
    if '<script' in book or re.search(r'<(?:link|img)[^>]+https?://', book):
        raise ValueError('Unexpected external assets')
    return {'html_anchors': len(check.ids), 'html_links': len(check.links), 'offline_assets': True}


def main():
    before = {p.name: digest(p) for p in DIST.glob('*.apk')}
    inventory = release_inventory()
    write_json(HERE / 'STORICO_RELEASE.json', inventory)
    book = build_html()
    (HERE / 'LabelBridge-documentazione.html').write_text(book, encoding='utf-8')
    checks = verify_html(book)
    current_checks = json.loads((DIST / 'VERIFICHE.json').read_text(encoding='utf-8'))
    checks.update({'application_version': VERSION, 'documentation_revision': REVISION,
                   'releases_checked': len(inventory['releases']),
                   'current_app_unit_tests': sum(int(s['tests']) for s in current_checks['unit_test_suites']),
                   'current_app_android_lint_errors': current_checks['android_lint_errors'],
                   'external_browser_incident_cause_confirmed': False,
                   'apk_files_unchanged': before == {p.name: digest(p) for p in DIST.glob('*.apk')}})
    if not checks['apk_files_unchanged']:
        raise ValueError('An APK changed during documentation generation')
    write_json(HERE / 'VERIFICA_DOCUMENTAZIONE.json', checks)
    names = [name for name, _, _ in DOCS] + ['STORICO_RELEASE.json', 'LabelBridge-documentazione.html', 'VERIFICA_DOCUMENTAZIONE.json']
    (HERE / 'SHA256SUMS.txt').write_text(''.join(digest(HERE / name) + '  ' + name + '\n' for name in names), encoding='ascii')
    names.append('SHA256SUMS.txt')
    output = DIST / f'Documentazione-LabelBridge-{VERSION}'
    output.mkdir(exist_ok=True)
    for name in names:
        shutil.copy2(HERE / name, output / name)
    archive = DIST / f'LabelBridge-{VERSION}-documentazione.zip'
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as bundle:
        for name in names:
            bundle.write(output / name, output.name + '/' + name)
    with zipfile.ZipFile(archive) as bundle:
        if bundle.testzip() is not None or len(bundle.namelist()) != len(names):
            raise ValueError('Documentation ZIP validation failed')
    print(json.dumps({'checks': checks, 'html': str(output / 'LabelBridge-documentazione.html'),
                      'zip': str(archive), 'zip_sha256': digest(archive)}, indent=2))


if __name__ == '__main__':
    main()
