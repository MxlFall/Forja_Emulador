#!/usr/bin/env python3
"""Project build audit: resolved binary identity, license-text coverage, OSV advisory check.
Never sends paths, secrets or user files. An unavailable advisory service is not a clean scan.
"""
import argparse, datetime, hashlib, json, re, sys, urllib.request
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
LOCK=json.loads((ROOT/'docs/dependency-lock.json').read_text())
def check_inventory(items,lock,base):
    if not isinstance(items,list): raise ValueError('Inventory is not a list')
    seen={}
    missing=[]
    for item in items:
        name=item['module']
        if name in seen: raise ValueError('Duplicate module: '+name)
        if name not in lock['maven']: raise ValueError('Unexpected module: '+name)
        seen[name]=item['sha256']
        group,artifact,version=name.split(':')
        folder=base/group/artifact/version
        notices=item.get('notices',[])+item.get('sourceNotices',[])
        valid=[]
        for file in notices:
            if not re.fullmatch(r'[A-Za-z0-9._-]+',file): raise ValueError('Invalid notice name')
            target=folder/file
            if not target.is_file() or target.is_symlink() or not 0<target.stat().st_size<=1048576:
                raise ValueError('Missing or invalid notice: '+name+'/'+file)
            if re.match(r'^(LICENSE|COPYING)([._-].*)?$',file,re.I): valid.append(file)
        if not valid: missing.append(name)
    if seen!=lock['maven']: raise ValueError('Runtime dependency lock mismatch')
    return sorted(missing)
def upstream_pending(items,lock,base):
    pending=[]
    for item in items:
        receipt=item.get('upstreamNoticeSource')
        if not receipt:continue
        name=item['module']
        group,artifact,version=name.split(':')
        folder=base/group/artifact/version
        if not re.fullmatch(r'[a-f0-9]{40}',receipt.get('commit','')) or not isinstance(receipt.get('files'),dict) or not receipt['files']:
            raise ValueError('Invalid upstream notice receipt: '+name)
        for file,digest in receipt['files'].items():
            if not re.fullmatch(r'[A-Za-z0-9._-]+',file) or not re.fullmatch(r'[a-f0-9]{64}',digest):
                raise ValueError('Invalid upstream notice digest: '+name)
            target=folder/file
            if not target.is_file() or target.is_symlink() or hashlib.sha256(target.read_bytes()).hexdigest()!=digest:
                raise ValueError('Upstream notice differs: '+name+'/'+file)
        approved=lock.get('approvedUpstreamNotices',{}).get(name)
        if not approved or approved.get('commit')!=receipt['commit'] or approved.get('files')!=receipt['files']:
            pending.append(name)
    return sorted(pending)
def queries(lock):
    result=[]
    for module in sorted(lock['maven']):
        group,artifact,version=module.split(':')
        result.append((module,{'package':{'ecosystem':'Maven','name':group+':'+artifact},'version':version}))
    result.append(('libarchive@'+lock['native']['commit'],{'commit':lock['native']['commit']}))
    return result
def interpret(data,subjects):
    rows=data.get('results')
    if not isinstance(rows,list) or len(rows)!=len(subjects): raise ValueError('Incomplete OSV response')
    findings=[]
    for subject,row in zip(subjects,rows):
        if not isinstance(row,dict) or row.get('next_page_token'): raise ValueError('Incomplete/paginated OSV response')
        values=row.get('vulns',[])
        if not isinstance(values,list): raise ValueError('Invalid OSV findings')
        for v in values:
            if not isinstance(v,dict) or not isinstance(v.get('id'),str) or not v['id']: raise ValueError('Invalid OSV advisory')
            findings.append({'component':subject,'id':v['id'],'modified':v.get('modified')})
    return findings
def selftest():
    import tempfile
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        lock={'maven':{'a:b:1':'0'*64},'native':{'commit':'a'*40}}
        items=[{'module':'a:b:1','sha256':'0'*64,'notices':[]}]
        assert check_inventory(items,lock,root)==['a:b:1']
        directory=root/'a/b/1';directory.mkdir(parents=True);(directory/'LICENSE').write_text('fixture')
        items[0]['sourceNotices']=['LICENSE']
        assert check_inventory(items,lock,root)==[]
        items[0]['sha256']='1'*64
        try:check_inventory(items,lock,root)
        except ValueError:pass
        else:raise AssertionError('Unexpected binary accepted')
        subjects=['a:b:1','native']
        assert interpret({'results':[{},{}]},subjects)==[]
        assert interpret({'results':[{'vulns':[{'id':'TEST-1'}]},{}]},subjects)[0]['id']=='TEST-1'
        for invalid in ({'results':[{}]},{'results':[{'next_page_token':'more'},{}]},{'results':[{'vulns':[{}]},{}]}):
            try:interpret(invalid,subjects)
            except ValueError:pass
            else:raise AssertionError('Incomplete scan accepted')
    print('Audit self-test: missing licenses, changed binaries, findings and incomplete responses checked.')
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('--self-test',action='store_true')
    gate=ap.add_mutually_exclusive_group()
    gate.add_argument('--enforce',action='store_true')
    gate.add_argument('--personal',action='store_true',help='Private validation: enforce binary identity, reviewed notices and advisory status; report unresolved distribution obligations')
    ap.add_argument('--inventory',type=Path,default=ROOT/'app/build/generated/dependencyNotices/inventory.json')
    ap.add_argument('--report',type=Path,default=ROOT/'app/build/generated/dependency-audit.json')
    ap.add_argument('--candidate-lock',type=Path,help='Diagnostic host test candidates only; never enforce for release')
    args=ap.parse_args()
    if args.self_test:selftest();return
    if args.candidate_lock and (args.enforce or args.personal):ap.error('Candidate report cannot approve a build')
    lock=json.loads(args.candidate_lock.read_text()) if args.candidate_lock else LOCK
    if args.candidate_lock:
        if lock.get('native')!=LOCK['native'] or not isinstance(lock.get('maven'),dict) or not lock['maven'] or any(not re.fullmatch(r'[a-f0-9]{64}',v) for v in lock['maven'].values()):raise ValueError('Invalid candidate inventory')
        missing=None
    else:
        items=json.loads(args.inventory.read_text())
        missing=check_inventory(items,lock,args.inventory.parent)
    native=ROOT/'app/build/generated/rar5Jni/libarchive-COPYING.txt'
    if missing is not None and (not native.is_file() or native.stat().st_size==0):missing.append('libarchive COPYING')
    if not args.candidate_lock:
        for name,digest in lock['reviewedNoticeHashes'].items():
            target=(args.inventory.parent/name.removeprefix('dependencies/')) if name.startswith('dependencies/') else native
            if not target.is_file() or target.is_symlink() or hashlib.sha256(target.read_bytes()).hexdigest()!=digest:
                raise ValueError('Reviewed notice missing or changed: '+name)
    pending=[] if args.candidate_lock else upstream_pending(items,lock,args.inventory.parent)
    q=queries(lock)
    result={'checkedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'binaryLock':'candidate-only' if args.candidate_lock else 'match','missingLicenseTexts':missing,'pendingUpstreamNoticeReview':pending,'advisoryStatus':'unavailable','findings':[],'scope':[name for name,_ in q]}
    try:
        req=urllib.request.Request('https://api.osv.dev/v1/querybatch',data=json.dumps({'queries':[v for _,v in q]}).encode(),headers={'Content-Type':'application/json','User-Agent':'Forja-build-audit/1'})
        with urllib.request.urlopen(req,timeout=45) as resp:
            raw=resp.read(2*1024*1024+1)
        if len(raw)>2*1024*1024:raise ValueError('OSV response too large')
        result['findings']=interpret(json.loads(raw),result['scope'])
        result['advisoryStatus']='findings' if result['findings'] else 'no-known-matches'
    except Exception as exc:
        result['advisoryError']=type(exc).__name__
    args.report.parent.mkdir(parents=True,exist_ok=True)
    args.report.write_text(json.dumps(result,indent=2)+'\n')
    print(json.dumps(result,indent=2))
    if args.personal:
        if result['advisoryStatus']!='no-known-matches':
            raise SystemExit('Private build blocked: advisories or unavailable scan.')
        if missing or pending:
            print('PRIVATE VALIDATION ONLY: unresolved license notices recorded; no public distribution approval.')
    if args.enforce and (missing or pending or result['advisoryStatus']!='no-known-matches'):
        raise SystemExit('Distribution blocked: missing/unreviewed license texts, advisories or unavailable scan.')
if __name__=='__main__':main()
