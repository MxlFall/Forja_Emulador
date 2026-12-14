#!/usr/bin/env python3
"""Private owner-test source snapshot; not a legal compliance determination."""
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import sys
from rpgm_source_audit import LOCK, verify_archive

ROOT=pathlib.Path(__file__).resolve().parents[1]
def git(path,*args):
    return subprocess.check_output(["git","-C",str(path),*args])
def archive(path, revision, out, label):
    if git(path,"rev-parse","HEAD").decode().strip()!=revision:
        raise ValueError("Unexpected source revision "+label)
    subprocess.run(["git","-C",str(path),"archive","--format=tar.gz",
        "--prefix="+label+"/","--output="+str(out),revision],check=True)

def notices(path,out,tracked=True):
    out.mkdir(parents=True,exist_ok=True)
    if tracked:
        paths=[path / x.decode("utf-8","surrogateescape") for x in git(path,"ls-files","-z").split(b"\0") if x]
    else:
        paths=path.rglob("*")
    count=0
    for file in paths:
        if not file.is_file() or file.is_symlink() or file.stat().st_size>2*1024*1024:
            continue
        if re.match(r"(?i)^(license|licence|copying|copyright|notice|legal|bsd-license|gpl|lgpl)([._-].*|$)",file.name):
            rel=file.relative_to(path)
            target=out/rel
            target.parent.mkdir(parents=True,exist_ok=True)
            shutil.copy2(file,target)
            count+=1
    if not count:
        print("Review needed: no separately named notices in "+str(path),flush=True)

def main():
    upstream=pathlib.Path(sys.argv[1]).resolve()
    out=pathlib.Path(sys.argv[2]).resolve()
    out.mkdir(parents=True,exist_ok=False)
    sources=out/"sources"; sources.mkdir()
    lock=json.loads(LOCK.read_text())
    jni=upstream/"app/jni"
    targets=[("mkxp-z-android",upstream,lock["upstream"])]
    for name,revision in sorted(lock["git_dependencies"].items()):
        targets.append((name,jni/name,revision))
    for name,links in lock["required_submodules"].items():
        for rel,revision in sorted(links.items()):
            targets.append((name+"-"+rel.replace("/","-"),jni/name/rel,revision))
    for label,path,revision in targets:
        archive(path,revision,sources/(label+".tar.gz"),label)
        notices(path,out/"notices"/label)
    spec=lock["archives"]["libiconv"]
    tar=jni/".forja-source-archives"/spec["file"]
    verify_archive(tar,spec)
    shutil.copy2(tar,sources/spec["file"])
    notices(jni/"libiconv",out/"notices"/"libiconv",False)
    commit=git(ROOT,"rev-parse","HEAD").decode().strip()
    archive(ROOT,commit,sources/"Forja-project.tar.gz","Forja-project")
    shutil.copy2(LOCK,out/"rpgm-source-lock.json")
    shutil.copy2(ROOT/"docs/rgss-release-checklist.md",out/"README-review.md")
    hashes={f.relative_to(out).as_posix():hashlib.sha256(f.read_bytes()).hexdigest()
            for f in sorted(out.rglob("*")) if f.is_file()}
    (out/"manifest.json").write_text(json.dumps({"forja_commit":commit,"files":hashes,
        "scope":"RGSS originals plus Forja build scripts and project source; private test only",
        "pending":"RenPy source archive and full license/corresponding-source review"},indent=2))
    print("Private source snapshot ready:",len(hashes),"files",flush=True)
if __name__=="__main__":
    main()
