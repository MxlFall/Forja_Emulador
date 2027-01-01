"""Check the signing identity of the published 1.1.19 even after ZIP retention.

Public digests from the consecutive "APK verificado" and "Certificado SHA-256"
lines of scripts/verify-apk.py in the original job below. The latter comes
from apksigner verify --print-certs on the actual signed APK.
https://github.com/MxlFall/Forja_Emulador/actions/runs/52843666022/job/163617100960
"""
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import subprocess

REPO = 'MxlFall/Forja_Emulador'
BRANCH = 'forja/storage-first-launch-111'
COMMIT = '469951bb31eecb3ddc3a1b91826bc6657774a19b'
RUN = 52843666022
JOB = 163617100960
ARTIFACT = 18284154317
NAME = 'Forja-v1.1.19-pessoal-protegido-ARM64'
APK_SHA256 = '286c0195bfd601d9a050437ff99c41c5628af078f378103e23b2f42dc941a1fa'
CERT_SHA256 = '11b511c221d49f6c9471a91398b401096bfd71b45c1a5c95e1434779d36b1ec6'
SIGN = 'Gerar APK pessoal com assinatura permanente'
PROTECT = 'Proteger APK pessoal antes de disponibilizar artefato público'
CHECK = 'Comparar certificado com o APK pessoal anterior real'


def require(ok, message):
    if not ok:
        raise ValueError(message)


def verify(run, job, listing, expected, now):
    require(expected.lower() == CERT_SHA256, 'Certificado divergente da versão 1.1.19')
    require(run['id'] == RUN and run['repository']['full_name'] == REPO and
            run['path'] == '.github/workflows/android-personal.yml' and
            run['event'] == 'push' and run['head_branch'] == BRANCH,
            'Origem da versão anterior divergente')
    require(job['id'] == JOB and job['run_id'] == RUN and job['name'] == 'personal',
            'Job pessoal da versão anterior divergente')
    for record in (run, job):
        require(record['head_sha'] == COMMIT and record['run_attempt'] == 1 and
                record['status'] == 'completed' and record['conclusion'] == 'success',
                'Publicação anterior sem confirmação')
    passed = {s['name'] for s in job['steps'] if s['conclusion'] == 'success'}
    require({CHECK, SIGN, PROTECT} <= passed, 'Verificação anterior incompleta')
    items = listing['artifacts']
    require(listing['total_count'] == len(items), 'Inventário de artefatos incompleto')
    found = [a for a in items if a['name'] == NAME or a['id'] == ARTIFACT]
    if found:
        require(len(found) == 1 and found[0]['name'] == NAME and found[0]['id'] == ARTIFACT,
                'Artefato divergente')
        if found[0]['expired'] is False:
            return 'archive'
        require(found[0]['expired'] is True, 'Expiração desconhecida')
    finished = datetime.fromisoformat(job['completed_at'].replace('Z', '+00:00'))
    require(now >= finished + timedelta(days=1), 'ZIP ausente antes do fim da retenção')
    return 'pinned'


def api(path):
    return json.loads(subprocess.check_output(['gh', 'api', f'repos/{REPO}/actions/{path}']))


def main():
    require(os.environ['GITHUB_REPOSITORY'] == REPO, 'Repositório divergente')
    gradle = subprocess.check_output(['git', 'show', COMMIT + ':app/build.gradle'], text=True)
    for key, value in [('applicationId', "'com.mxlfall.forjaemulador'"),
                       ('versionName', "'1.1.19'"), ('versionCode', '30')]:
        require(re.findall(r'(?m)^\s*' + key + r'\s+(\S+)\s*$', gradle) == [value],
                'Identidade da versão anterior divergente')
    mode = verify(api(f'runs/{RUN}'), api(f'jobs/{JOB}'), api(f'runs/{RUN}/artifacts?per_page=100'),
                  os.environ['FORJA_CERT_SHA256'], datetime.now(timezone.utc))
    with Path(os.environ['GITHUB_OUTPUT']).open('a') as out:
        print('source=' + mode, file=out)
        print('apk_sha256=' + APK_SHA256, file=out)
    if mode == 'pinned':
        print('ZIP da 1.1.19 fora da retenção. Conferida a impressão digital registrada pelo apksigner na publicação original.')
    else:
        print('ZIP da 1.1.19 disponível. Conferência direta obrigatória.')


if __name__ == '__main__':
    main()
