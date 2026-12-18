"""Relocate the Android PDF library separately from the app's stripped copy."""
import io,zipfile,sys,hashlib
from pathlib import Path
T=Path(__file__).resolve().parents[1]/'tools'
def original():
    f=T/'pdfbox.aar'
    assert hashlib.sha256(f.read_bytes()).hexdigest()=='30277f879cfd571db2a137582c95516a0d4ea6778e945519bc58ca93d57d88c7'
    return zipfile.ZipFile(f)
def add_assets(z):
    with original() as a:
        for n in a.namelist():
            if n.startswith('assets/com/tom_roush/') and not n.endswith('/'):
                n2=n.replace('tom_roush','pdf_local')
                z.writestr(n2,a.read(n),compress_type=zipfile.ZIP_DEFLATED)
    for n in ['OFL.txt','Apache-2.0.txt','SC-Regular.ttf','pdfbox-notice.txt']:
        z.write(T/n,'assets/localoppo/'+n,compress_type=zipfile.ZIP_DEFLATED)
if __name__=='__main__':
    with original() as aar,zipfile.ZipFile(io.BytesIO(aar.read('classes.jar'))) as a,zipfile.ZipFile(sys.argv[1],'w') as b:
        for n in a.namelist():
            if n.endswith('.class'):
                assert n.startswith('com/tom_roush/')
                b.writestr(n.replace('tom_roush','pdf_local'),a.read(n).replace(b'tom_roush',b'pdf_local'))
