"""Lower the shared launcher syntax for the stock Android 10 WebView, at build time only."""
from pathlib import Path
import base64, hashlib, io, subprocess, sys, tarfile, tempfile, urllib.request

URL='https://registry.npmjs.org/@esbuild/linux-x64/-/linux-x64-0.25.12.tgz'
INTEGRITY='uqZMTLr/zR/ed4jIGnwSLkaHmPjOjJvnm6TVVitAa08SLS9Z0VM8wIRx7gWbJB5/J54YuIMInDquWyYvQLZkgw=='

def prepare(out):
    source=Path(__file__).resolve().parents[1]/'app/src/main/assets/forja-start.js'
    dest=out/'webview74'/source.name
    dest.parent.mkdir(parents=True,exist_ok=True)
    with urllib.request.urlopen(URL,timeout=45) as response:
        package=response.read(8*1024*1024)
    if hashlib.sha512(package).digest()!=base64.b64decode(INTEGRITY):
        raise SystemExit('esbuild 0.25.12 SHA-512 mismatch')
    with tempfile.TemporaryDirectory() as directory,tarfile.open(fileobj=io.BytesIO(package),mode='r:gz') as archive:
        tool=Path(directory)/'esbuild'
        tool.write_bytes(archive.extractfile('package/bin/esbuild').read())
        tool.chmod(0o700)
        subprocess.run([tool,'--target=chrome74','--charset=utf8','--outfile='+str(dest),source],check=True)
    subprocess.run(['node','--check',dest],check=True)
    print('WebView 74',hashlib.sha256(dest.read_bytes()).hexdigest())

if __name__=='__main__':
    prepare(Path(sys.argv[1]))
