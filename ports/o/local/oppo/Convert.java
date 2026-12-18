package local.oppo;
import android.content.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.graphics.*;
import android.graphics.pdf.*;
import android.graphics.pdf.content.PdfPageTextContent;
import android.os.*;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;
import java.nio.file.Files;

final class Convert {
 static class Notice extends IOException {Notice(String s){super(s);}}
 static void check(BooleanSupplier cancel)throws IOException{if(cancel.getAsBoolean())throw new InterruptedIOException();}
 static String name(ContentResolver r,Uri u){
    if("file".equals(u.getScheme()))return clean(u.getLastPathSegment());
    String s=null;
    try(Cursor c=r.query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
        if(c!=null&&c.moveToFirst())s=c.getString(0);
    }catch(Exception ignored){}
    return clean(s);
 }
 static String clean(String s){
    if(s==null)s="文档";
    s=s.replaceFirst("\\.[^.]*$","").replaceAll("[\\p{Cntrl}/\\\\:*?\"<>|]","_").replaceAll("^[. ]+|[. ]+$","");
    if(s.isEmpty())s="文档";
    return s.substring(0,Math.min(s.length(),55));
 }
 static File unique(File dir,String stem,String ext)throws IOException{
    for(int i=0;i<10000;i++){
        File f=new File(dir,stem+(i==0?"":" ("+i+")")+ext);
        if(!f.exists())return f;
    }
    throw new IOException();
 }
 static File run(Context c,int k,List<Uri> files,BooleanSupplier cancel)throws Exception{
    File dir=Routes.base();
    if(!dir.mkdirs()&&!dir.isDirectory())throw new Notice("无法创建 Documents，请检查文件访问权限。");
    if(files.size()>80)throw new Notice("请一次选择不超过 80 张图片。");
    String base=name(c.getContentResolver(),files.get(0));
    File temp=File.createTempFile(".localdoc-",".part",dir);
    File cache=null;
    try{
       String ext=new String[]{".docx",".xlsx",".pptx","",".pdf",""}[k];
       if(k==4)images(c,files,temp,cancel);
       else{
          if(k==5){
              temp.delete();
              if(!temp.mkdir())throw new IOException();
              base+="-图片";
          }
          cache=File.createTempFile("source-",".pdf",c.getCacheDir());
          try(InputStream in=c.getContentResolver().openInputStream(files.get(0));OutputStream out=new BufferedOutputStream(new FileOutputStream(cache))){
              byte[] buf=new byte[65536];int n;long size=0;
              while((n=in.read(buf))!=-1){
                  check(cancel);
                  if((size+=n)>512L*1024*1024)throw new Notice("请选择小于 512 MB 的 PDF。");
                  out.write(buf,0,n);
              }
          }
          try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(cache,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd)){
             if(pdf.getPageCount()==0)throw new Notice("PDF 没有页面。");
             if(k<2&&Build.VERSION.SDK_INT<35)throw new Notice("提取 PDF 文字需要 Android 15 或更高版本。");
             if(k==5){
                 for(int j=0;j<pdf.getPageCount();j++){
                   check(cancel);
                   try(PdfRenderer.Page p=pdf.openPage(j);OutputStream out=new BufferedOutputStream(new FileOutputStream(new File(temp,String.format(Locale.US,"%04d.jpg",j+1))))){render(p,out);}
                 }
             }else try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))){
                if(k==2)slides(c,pdf,zip,cancel);
                else text(pdf,zip,k==1,cancel);
             }
          }
       }
       check(cancel);
       File result;
       synchronized(Convert.class){
          result=unique(dir,base,ext);
          Files.move(temp.toPath(),result.toPath());
       }
       if(result.isFile())try{MediaScannerConnection.scanFile(c,new String[]{result.getAbsolutePath()},null,null);}catch(Exception ignored){}
       return result;
    }finally{
       if(cache!=null)cache.delete();
       if(temp.isDirectory()){File[] parts=temp.listFiles();if(parts!=null)for(File part:parts)if(part.getName().matches("\\d+\\.jpg"))part.delete();}
       temp.delete();
    }
 }
 static void images(Context c,List<Uri> files,File temp,BooleanSupplier cancel)throws Exception{
    PdfDocument pdf=new PdfDocument();
    try(OutputStream out=new BufferedOutputStream(new FileOutputStream(temp))){
       int index=0;
       for(Uri uri:files){
         check(cancel);
         Bitmap img=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),uri),(decoder,info,source)->{
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            double scale=Math.min(1.0,2400.0/Math.max(w,h));
            decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
         });
         int w=img.getWidth(),h=img.getHeight();float scale=842f/Math.max(w,h);
         w=Math.max(1,Math.round(w*scale));h=Math.max(1,Math.round(h*scale));
         PdfDocument.Page page=pdf.startPage(new PdfDocument.PageInfo.Builder(w,h,++index).create());
         try{
             page.getCanvas().drawColor(Color.WHITE);
             page.getCanvas().drawBitmap(img,null,new Rect(0,0,w,h),new Paint(Paint.FILTER_BITMAP_FLAG));
         }finally{pdf.finishPage(page);img.recycle();}
       }
       pdf.writeTo(out);
    }finally{pdf.close();}
 }
 static void render(PdfRenderer.Page page,OutputStream out)throws IOException{
    int w=page.getWidth(),h=page.getHeight();
    float scale=2200f/Math.max(w,h);
    Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);
    try{
        b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException();
    }finally{b.recycle();}
 }
 static final String HEADER="<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
 static final String OFFICE="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
 static final String REL="<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">";
 static final String TYPE="application/vnd.openxmlformats-officedocument.";
 static final String CT="<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>";
 static String type(String path,String kind){return "<Override PartName=\"/"+path+"\" ContentType=\""+TYPE+kind+"+xml\"/>";}
 static String rel(int n,String kind,String target){return "<Relationship Id=\"rId"+n+"\" Type=\""+OFFICE+"/"+kind+"\" Target=\""+target+"\"/>";}
 static String esc(String s){return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]","").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
 static void put(ZipOutputStream z,String path,String s)throws IOException{
    z.putNextEntry(new ZipEntry(path));write(z,HEADER+s);z.closeEntry();
 }
 static void write(ZipOutputStream z,String s)throws IOException{z.write(s.getBytes(StandardCharsets.UTF_8));}
 static void text(PdfRenderer pdf,ZipOutputStream z,boolean excel,BooleanSupplier cancel)throws Exception{
    String main=excel?"xl/workbook.xml":"word/document.xml";
    put(z,"_rels/.rels",REL+rel(1,"officeDocument",main)+"</Relationships>");
    String ns=" xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"";
    if(excel){
       put(z,"[Content_Types].xml",CT+type(main,"spreadsheetml.sheet.main")+type("xl/worksheets/sheet1.xml","spreadsheetml.worksheet")+"</Types>");
       put(z,main,"<workbook"+ns+" xmlns:r=\""+OFFICE+"\"><sheets><sheet name=\"PDF\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
       put(z,"xl/_rels/workbook.xml.rels",REL+rel(1,"worksheet","worksheets/sheet1.xml")+"</Relationships>");
       z.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
       write(z,HEADER+"<worksheet"+ns+"><cols><col min=\"1\" max=\"1\" width=\"9\" customWidth=\"1\"/><col min=\"2\" max=\"2\" width=\"70\" customWidth=\"1\"/></cols><sheetData>");
    }else{
       put(z,"[Content_Types].xml",CT+type(main,"wordprocessingml.document.main")+"</Types>");
       z.putNextEntry(new ZipEntry(main));
       write(z,HEADER+"<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>");
    }
    int row=0,blank=0;
    for(int i=0;i<pdf.getPageCount();i++){
       check(cancel);
       int start=row;
       try(PdfRenderer.Page page=pdf.openPage(i)){
          if(!excel&&i>0)write(z,"<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>");
          for(PdfPageTextContent entry:page.getTextContents()){
            for(String line:entry.getText().split("\\r\\n|[\\n\\r]")){
              if(line.trim().isEmpty())continue;
              row++;
              if(excel){
                if(row>1048576||line.length()>32767)throw new Notice("内容超过 Excel 单元格或行数限制。");
                write(z,"<row r=\""+row+"\"><c t=\"n\"><v>"+(i+1)+"</v></c>");
                String[] cells=line.trim().split("\\t+| {2,}",1024);
                for(String cell:cells)write(z,"<c t=\"inlineStr\"><is><t xml:space=\"preserve\">"+esc(cell)+"</t></is></c>");
                write(z,"</row>");
              }else write(z,"<w:p><w:r><w:t xml:space=\"preserve\">"+esc(line)+"</w:t></w:r></w:p>");
            }
          }
       }
       if(row==start)blank++;
    }
    if(row==0)throw new Notice("此 PDF 没有可提取的文字。扫描件可选择「转换为 PPT」或「PDF 转图片」。");
    if(blank>0)throw new Notice("有 "+blank+" 页未读到文字。为避免缺页，已停止转换，可改用「转换为 PPT」。");
    write(z,excel?"</sheetData></worksheet>":"<w:sectPr/></w:body></w:document>");z.closeEntry();
 }
 static void slides(Context c,PdfRenderer pdf,ZipOutputStream z,BooleanSupplier cancel)throws Exception{
    StringBuilder ct=new StringBuilder(CT+"<Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>"+type("ppt/presentation.xml","presentationml.presentation.main"));
    StringBuilder links=new StringBuilder(REL+rel(1,"slideMaster","slideMasters/slideMaster1.xml"));
    StringBuilder ids=new StringBuilder();
    String namespaces=" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\""+OFFICE+"\"";
    put(z,"_rels/.rels",REL+rel(1,"officeDocument","ppt/presentation.xml")+"</Relationships>");
    try(ZipInputStream master=new ZipInputStream(c.getAssets().open("localoppo/master.zip"))){
        ZipEntry e;byte[] buf=new byte[8192];
        while((e=master.getNextEntry())!=null){
            String name=e.getName();
            if(name.endsWith(".xml"))ct.append(type(name,name.contains("/theme/")?"theme":name.contains("/slideLayouts/")?"presentationml.slideLayout":"presentationml.slideMaster"));
            z.putNextEntry(new ZipEntry(name));int n;while((n=master.read(buf))!=-1)z.write(buf,0,n);z.closeEntry();
        }
    }
    int W=9144000,H=6858000;
    for(int i=1;i<=pdf.getPageCount();i++){
        check(cancel);
        String slide="slide"+i+".xml",image="page"+i+".jpg";
        try(PdfRenderer.Page p=pdf.openPage(i-1)){
           if(i==1)H=Math.max(914400,Math.min(45720000,(int)Math.round(W*(double)p.getHeight()/p.getWidth())));
           double scale=Math.min((double)W/p.getWidth(),(double)H/p.getHeight());
           int w=(int)Math.round(scale*p.getWidth()),h=(int)Math.round(scale*p.getHeight());
           z.putNextEntry(new ZipEntry("ppt/media/"+image));render(p,z);z.closeEntry();
           ct.append(type("ppt/slides/"+slide,"presentationml.slide"));
           links.append(rel(i+1,"slide","slides/"+slide));
           ids.append("<p:sldId id=\""+(255+i)+"\" r:id=\"rId"+(i+1)+"\"/>");
           put(z,"ppt/slides/_rels/"+slide+".rels",REL+rel(1,"slideLayout","../slideLayouts/slideLayout7.xml")+rel(2,"image","../media/"+image)+"</Relationships>");
           put(z,"ppt/slides/"+slide,"<p:sld"+namespaces+"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:pic><p:nvPicPr><p:cNvPr id=\"2\" name=\"Page "+i+"\"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr><p:blipFill><a:blip r:embed=\"rId2\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr><a:xfrm><a:off x=\""+((W-w)/2)+"\" y=\""+((H-h)/2)+"\"/><a:ext cx=\""+w+"\" cy=\""+h+"\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic></p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>");
        }
    }
    put(z,"ppt/presentation.xml","<p:presentation"+namespaces+"><p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst><p:sldIdLst>"+ids+"</p:sldIdLst><p:sldSz cx=\""+W+"\" cy=\""+H+"\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/></p:presentation>");
    put(z,"ppt/_rels/presentation.xml.rels",links+"</Relationships>");put(z,"[Content_Types].xml",ct+"</Types>");
 }
}
