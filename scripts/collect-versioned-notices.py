#!/usr/bin/env python3
"""Collect version-tagged source notices as build assets, never execute upstream code.
Tag candidates are not assertions of existence. Record commit and file digests for review.
No source tree, credentials, or user files are included in the APK.
"""
import hashlib, json, os, re, subprocess, sys, tempfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
SOURCES=json.loads((ROOT/'docs/dependency-notice-sources.json').read_text())
LOCK=json.loads((ROOT/'docs/dependency-lock.json').read_text())
NOTICE=re.compile(r'^(LICENSE|COPYING|NOTICE|COPYRIGHT)([._-][A-Za-z0-9._-]+)?$',re.I)
ENV=dict(os.environ,GIT_TERMINAL_PROMPT='0',GIT_CONFIG_NOSYSTEM='1',GIT_CONFIG_GLOBAL=os.devnull)
for key in list(ENV):
    if key.startswith('GIT_CONFIG_KEY_') or key.startswith('GIT_CONFIG_VALUE_') or key in ('GIT_CONFIG_COUNT','GIT_CONFIG_PARAMETERS','GIT_ASKPASS','SSH_ASKPASS'):
        ENV.pop(key,None)
def git(root,*args):
    return subprocess.run(['git','-C',str(root),'-c','credential.helper=','-c','protocol.file.allow=never',*args],stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=45,check=True,env=ENV).stdout
def sha(data):
    return hashlib.sha256(data).hexdigest()
def fetch(item,folder,config):
    name=item['module']
    repo=config['repository']
    if not re.fullmatch(r'https://github\.com/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+\.git',repo):
        raise ValueError('Invalid notice repository')
    version=name.rsplit(':',1)[1]
    approved=LOCK.get('approvedUpstreamNotices',{}).get(name)
    with tempfile.TemporaryDirectory(prefix='forja-notices-') as tmp:
        git(tmp,'init','--bare','--quiet')
        git(tmp,'remote','add','origin',repo)
        tag=None
        if approved:
            commit=approved['commit']
            if not re.fullmatch(r'[a-f0-9]{40}',commit):raise ValueError('Invalid pinned notice commit')
            git(tmp,'fetch','--quiet','--no-tags','--depth','1','origin',commit)
        else:
            for possible in config['tags']:
                if not re.fullmatch(r'[A-Za-z0-9_.-]+',possible) or not possible.endswith(version):
                    raise ValueError('Invalid notice tag')
                try:git(tmp,'fetch','--quiet','--no-tags','--depth','1','origin','refs/tags/'+possible)
                except subprocess.CalledProcessError:continue
                tag=possible
                break
            if tag is None:return None
        commit=git(tmp,'rev-parse','FETCH_HEAD^{commit}').decode().strip()
        if approved and commit!=approved['commit']:raise ValueError('Pinned notice commit differs')
        files={}
        for row in git(tmp,'ls-tree','-z',commit).split(b'\0'):
            if not row:continue
            meta,path=row.split(b'\t',1)
            mode,kind,oid=meta.decode().split()
            if kind!='blob' or mode not in ('100644','100755'):continue
            try:filename=path.decode('ascii')
            except UnicodeDecodeError:continue
            if not NOTICE.fullmatch(filename):continue
            size=int(git(tmp,'cat-file','-s',oid))
            if not 0<size<=1048576:continue
            data=git(tmp,'cat-file','blob',oid)
            if b'\0' in data or not data.strip():continue
            try:data.decode('utf-8-sig')
            except UnicodeDecodeError:continue
            files[filename]=data
        if not any(re.match(r'^(LICENSE|COPYING)([._-].*)?$',k,re.I) for k in files):return None
        digests={k:sha(v) for k,v in sorted(files.items())}
        if approved and digests!=approved['files']:raise ValueError('Pinned notice text differs')
        for filename,data in files.items():
            target=folder/filename
            if target.exists() and target.read_bytes()!=data:raise ValueError('Conflicting notice: '+filename)
        for filename,data in files.items():
            (folder/filename).write_bytes(data)
        return {'repository':repo,'tag':tag,'commit':commit,'files':digests}
def main():
    dest=Path(sys.argv[1])
    inv=dest/'inventory.json'
    items=json.loads(inv.read_text())
    for item in items:
        name=item['module']
        if name not in SOURCES:continue
        notices=item.get('notices',[])+item.get('sourceNotices',[])
        if any(re.match(r'^(LICENSE|COPYING)([._-].*)?$',x,re.I) for x in notices):continue
        group,artifact,version=name.split(':')
        folder=dest/group/artifact/version
        try:
            receipt=fetch(item,folder,SOURCES[name])
            if receipt:
                item['upstreamNoticeSource']=receipt
                item['sourceNotices']=sorted(set(item.get('sourceNotices',[])+list(receipt['files'])))
                print('Versioned notices:',name,json.dumps(receipt,sort_keys=True))
            else:print('No verified versioned notice found:',name)
        except (OSError,ValueError,subprocess.SubprocessError) as exc:
            item['upstreamNoticeError']=type(exc).__name__
            print('Notice acquisition incomplete:',name,type(exc).__name__)
    inv.write_text(json.dumps(items,indent=2)+'\n')
if __name__=='__main__':main()
