from io import BytesIO
from zipfile import ZipFile, ZIP_DEFLATED
def blank_theme():
    # Blank Office theme, master, and layouts. No example slide or personal metadata.
    from pptx import Presentation
    buf=BytesIO()
    Presentation().save(buf)
    target=BytesIO()
    with ZipFile(buf) as template, ZipFile(target,'w',ZIP_DEFLATED) as out:
        for p in template.namelist():
            if p.startswith(('ppt/slideMasters/','ppt/slideLayouts/','ppt/theme/')):
                out.writestr(p,template.read(p))
    return target.getvalue()
