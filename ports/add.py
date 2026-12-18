import sys,zipfile,re,os
original,out,dex=sys.argv[1:]
with zipfile.ZipFile(original) as a, zipfile.ZipFile(out,'w') as b:
    n=0
    for i in a.infolist():
        if re.match('META-INF/[^/]+[.](?:RSA|DSA|EC|MF|SF)$',i.filename,re.I):continue
        if re.match(r'^classes\d*\.dex$',i.filename):n+=1
        content=a.read(i)
        if i.filename=='AndroidManifest.xml' and os.path.basename(original)=='o.apk':
            from manifest import trim
            content=trim(content)
        if os.path.basename(original)=='o.apk' and re.fullmatch(r'classes\d*\.dex',i.filename):
            patch=os.path.join(os.path.dirname(dex),'fix-'+i.filename)
            if os.path.isfile(patch):
                with open(patch,'rb') as f:content=f.read()
        if re.fullmatch(r'classes\d*\.dex',i.filename):
            i.compress_type=zipfile.ZIP_DEFLATED
        i.extra=b''
        b.writestr(i,content)
    name='classes%d.dex'%(n+1)
    assert name not in a.namelist()
    b.write(dex,name,compress_type=zipfile.ZIP_DEFLATED)
    if os.path.basename(original)=='o.apk':
        from slides import blank_theme
        from box import add_assets
        add_assets(b)
        b.writestr('assets/localoppo/master.zip',blank_theme())






