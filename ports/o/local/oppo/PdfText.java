package local.oppo;

import android.content.Context;
import com.pdf_local.pdfbox.android.PDFBoxResourceLoader;
import com.pdf_local.pdfbox.contentstream.operator.Operator;
import com.pdf_local.pdfbox.cos.*;
import com.pdf_local.pdfbox.io.MemoryUsageSetting;
import com.pdf_local.pdfbox.pdfparser.PDFStreamParser;
import com.pdf_local.pdfbox.pdfwriter.ContentStreamWriter;
import com.pdf_local.pdfbox.pdmodel.*;
import com.pdf_local.pdfbox.pdmodel.common.PDStream;
import com.pdf_local.pdfbox.pdmodel.font.*;
import java.io.*;
import java.util.*;

final class PdfText implements Closeable {
    static final class State {
        COSName key;
        PDFont font;
        float fs,word,space,scale=100;
        int mode;
        State(){}
        State(State s){key=s.key;font=s.font;fs=s.fs;word=s.word;space=s.space;scale=s.scale;mode=s.mode;}
    }
    static final class Run {
        final int page,start,end;
        final String initial;
        final State style;
        final float width;
        final String op;
        Run(int page,int start,int end,String text,State style,float w,String op){
            this.page=page;this.start=start;this.end=end;initial=text;this.style=new State(style);width=w;this.op=op;
        }
        long id(){return ((long)page<<32)|end;}
    }
    static final class Page {
        final PDPage page;
        final List<Object> tokens;
        final List<Run> runs=new ArrayList<>();
        Page(PDPage p,List<Object> t){page=p;tokens=t;}
    }
    final PDDocument doc;
    final Context context;
    PDType0Font fallback;
    final TreeMap<Integer,Integer> unicode=new TreeMap<>();
    final int count;
    PdfText(Context c,File input)throws Exception{
        context=c;PDFBoxResourceLoader.init(c);
        doc=PDDocument.load(input,MemoryUsageSetting.setupMixed(24L<<20,512L<<20).setTempDir(c.getCacheDir()));
        try{
            count=doc.getNumberOfPages();
            if(count<1)throw new Convert.Notice("PDF 没有页面。");
            if(doc.isEncrypted()||!doc.getCurrentAccessPermission().canModify())
                throw new Convert.Notice("此 PDF 已加密或限制编辑。");
            if(!doc.getSignatureDictionaries().isEmpty())
                throw new Convert.Notice("此 PDF 含数字签名，编辑会使签名失效。");
        }catch(Exception|Error e){doc.close();throw e;}
    }
    @Override public void close()throws IOException{doc.close();}
    static float n(Object x){return ((COSNumber)x).floatValue();}
    static float read(State s,COSString str,StringBuilder out)throws IOException{
        ByteArrayInputStream in=new ByteArrayInputStream(str.getBytes());
        float width=0;
        while(in.available()>0){
            int before=in.available();
            int code=s.font.readCode(in);
            if(before<=in.available())throw new IOException();
            String t=s.font.toUnicode(code);
            if(t==null||t.isEmpty()||t.indexOf('\ufffd')>=0||t.indexOf(0)>=0)throw new IOException();
            out.append(t);
            width+=s.font.getWidth(code)*s.fs/1000f+s.space+((code==32&&before-in.available()==1)?s.word:0);
        }
        return width;
    }
    static Run readRun(int page,int index,String op,List<Object> t,State s)throws IOException{
        if(s.font==null||s.font.isVertical()||s.font instanceof PDType3Font||s.mode>2||s.fs<=0||s.scale<=0)return null;
        Object data=t.get(index-1);StringBuilder text=new StringBuilder();float width=0;
        if(data instanceof COSString)width=read(s,(COSString)data,text);
        else if(data instanceof COSArray){
            COSArray a=(COSArray)data;
            for(int i=0;i<a.size();i++){
                COSBase el=a.getObject(i);
                if(el instanceof COSString)width+=read(s,(COSString)el,text);
                else if(el instanceof COSNumber)width-=n(el)*s.fs/1000f;
                else return null;
            }
        }else return null;
        String original=text.toString();
        if(original.trim().isEmpty()||original.length()>4096||width<=0||!Float.isFinite(width))return null;
        return new Run(page,index-(op.equals("\"")?3:1),index,original,s,width,op);
    }
    Page readPage(int page)throws Exception{
        PDPage p=doc.getPage(page);PDResources res=p.getResources();
        PDFStreamParser parser=new PDFStreamParser(p);parser.parse();
        List<Object> t=parser.getTokens();Page data=new Page(p,t);
        if(res==null)return data;
        State state=new State();Deque<State> stack=new ArrayDeque<>();
        boolean text=false;int marked=0,skip=-1;
        for(int i=0;i<t.size();i++){
            if(!(t.get(i) instanceof Operator))continue;
            String op=((Operator)t.get(i)).getName();
            switch(op){
                case "q":stack.push(new State(state));break;
                case "Q":if(!stack.isEmpty())state=stack.pop();break;
                case "BT":text=true;break;
                case "ET":text=false;break;
                case "BDC":case "BMC":
                    marked++;
                    if(skip<0&&"BDC".equals(op)&&i>0&&t.get(i-1) instanceof COSDictionary &&
                        ((COSDictionary)t.get(i-1)).containsKey(COSName.getPDFName("ActualText")))skip=marked;
                    break;
                case "EMC":if(marked==skip)skip=-1;marked--;break;
                case "Tf":
                    state.font=null;state.key=(COSName)t.get(i-2);state.fs=n(t.get(i-1));
                    try{state.font=res.getFont(state.key);}catch(IOException|RuntimeException ex){state.font=null;}break;
                case "Tr":state.mode=(int)n(t.get(i-1));break;
                case "Tz":state.scale=n(t.get(i-1));break;
                case "Tc":state.space=n(t.get(i-1));break;
                case "Tw":state.word=n(t.get(i-1));break;
                case "\"":state.word=n(t.get(i-3));state.space=n(t.get(i-2));
                case "'":case "Tj":case "TJ":
                    if(text&&skip<0){
                        try{Run r=readRun(page,i,op,t,state);if(r!=null)data.runs.add(r);}
                        catch(IOException|RuntimeException unsupported){/* Unknown glyphs cannot be safely rewritten. */}
                    }break;
            }
        }
        return data;
    }
    static Operator op(String name){return Operator.getOperator(name);}
    static void cmd(List<Object> out,float val,String name){out.add(new COSFloat(val));out.add(op(name));}
    static void type(List<Object> out,COSName key,float size){out.add(key);cmd(out,size,"Tf");}
    static PDResources resources(PDPage p){
        COSDictionary res=new COSDictionary(p.getResources().getCOSObject());
        COSDictionary fonts=res.getCOSDictionary(COSName.FONT);
        if(fonts!=null)res.setItem(COSName.FONT,new COSDictionary(fonts));
        PDResources local=new PDResources(res);p.setResources(local);return local;
    }
    PDFont choose(State old,String txt)throws Exception{
        try{
            if(!txt.isEmpty()){
                byte[] bytes=old.font.encode(txt);
                StringBuilder rt=new StringBuilder();
                read(old,new COSString(bytes),rt);
                if(rt.toString().equals(txt))return old.font;
            }else return old.font;
        }catch(Exception noMatch){/* Subsets usually lack newly typed glyphs. */}
        if(fallback==null){
            try(InputStream font=context.getAssets().open("localoppo/SC-Regular.ttf")){
                fallback=PDType0Font.load(doc,font,true);
            }
        }
        try{fallback.encode(txt);}catch(IllegalArgumentException e){throw new Convert.Notice("新文字包含不支持的字符，请换用常用汉字、字母或数字。");}
        for(int i=0;i<txt.length();){
            int cp=txt.codePointAt(i);
            fallback.addToSubset(cp);
            byte[] raw=fallback.encode(new String(Character.toChars(cp)));
            if(raw.length!=2)throw new IOException("Identity-H encoding required");
            int cid=((raw[0]&255)<<8)|(raw[1]&255);
            Integer prior=unicode.put(cid,cp);
            if(prior!=null&&prior.intValue()!=cp)throw new Convert.Notice("两种字符共用同一个字形，无法准确保留文字。请替换其中一个字符。");
            i+=Character.charCount(cp);
        }
        return fallback;
    }
    void finishFont()throws IOException{
        fallback.subset();
        // Build ToUnicode from the actual input, since a glyph may also represent a Kangxi radical.
        StringBuilder b=new StringBuilder("/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n"+
            "/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n"+
            "/CMapName /Adobe-Identity-UCS def\n/CMapType 2 def\n1 begincodespacerange\n<0000> <FFFF>\nendcodespacerange\n");
        int left=unicode.size(),block=0;
        for(Map.Entry<Integer,Integer> e:unicode.entrySet()){
            if(block==0){block=Math.min(100,left);b.append(block).append(" beginbfchar\n");}
            b.append(String.format(Locale.ROOT,"<%04X> <",e.getKey()));
            for(char ch:Character.toChars(e.getValue()))b.append(String.format(Locale.ROOT,"%04X",(int)ch));
            b.append(">\n");
            if(--block==0)b.append("endbfchar\n");
            --left;
        }
        b.append("endcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n");
        PDStream stream=new PDStream(doc);
        try(OutputStream output=stream.createOutputStream(COSName.FLATE_DECODE)){
            output.write(b.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }
        fallback.getCOSObject().setItem(COSName.TO_UNICODE,stream);
    }
    static boolean needsAdvance(List<Object> t,int after){
        for(int i=after;i<t.size();i++)if(t.get(i) instanceof Operator){
            switch(((Operator)t.get(i)).getName()){
                case "ET":case "BT":case "T*":case "Tm":case "Td":case "TD":case "'":case "\"":return false;
                case "Tj":case "TJ":return true;
            }
        }
        return false;
    }
    void writeRun(List<Object> out,PDResources resources,Run r,String txt,boolean advanceNeeded)throws Exception{
        State s=r.style;
        if(r.op.equals("\"")){cmd(out,s.word,"Tw");cmd(out,s.space,"Tc");}
        if(r.op.equals("'")||r.op.equals("\""))out.add(op("T*"));
        PDFont font=choose(s,txt);
        float advance=txt.isEmpty()?0:font.getStringWidth(txt)*s.fs/1000f;
        if(!Float.isFinite(advance)||advance<0)throw new Convert.Notice("无法计算新文字的宽度。");
        float ratio=advance>r.width?r.width/advance:1;
        if(ratio<0.25f)throw new Convert.Notice("第 "+(r.page+1)+" 页有一段文字过长，请缩短后再保存。");
        if(font!=s.font)type(out,resources.add(font),s.fs);
        if(s.space!=0)cmd(out,0,"Tc");
        if(s.word!=0)cmd(out,0,"Tw");
        if(ratio!=1)cmd(out,s.scale*ratio,"Tz");
        // Use a numeric TJ displacement to keep all following glyph origins unchanged.
        COSString encoded=new COSString(txt.isEmpty()?new byte[0]:font.encode(txt));
        if(advanceNeeded){
            COSArray tj=new COSArray();
            tj.add(encoded);tj.add(new COSFloat((advance-r.width/ratio)*1000f/s.fs));
            out.add(tj);out.add(op("TJ"));
        }else{out.add(encoded);out.add(op("Tj"));}
        if(ratio!=1)cmd(out,s.scale,"Tz");
        if(s.space!=0)cmd(out,s.space,"Tc");
        if(s.word!=0)cmd(out,s.word,"Tw");
        if(font!=s.font)type(out,s.key,s.fs);
    }
    void save(Map<Long,String> changes,File dest)throws Exception{
        Set<Integer> pages=new TreeSet<>();
        for(long id:changes.keySet())pages.add((int)(id>>>32));
        int written=0;
        for(int idx:pages){
            Page page=readPage(idx);PDResources res=resources(page.page);
            ArrayList<Object> out=new ArrayList<>();int start=0;
            for(Run r:page.runs)if(changes.containsKey(r.id())){
                out.addAll(page.tokens.subList(start,r.start));
                writeRun(out,res,r,changes.get(r.id()),needsAdvance(page.tokens,r.end+1));start=r.end+1;written++;
            }
            out.addAll(page.tokens.subList(start,page.tokens.size()));
            PDStream stream=new PDStream(doc);
            try(OutputStream f=stream.createOutputStream(COSName.FLATE_DECODE)){
                new ContentStreamWriter(f).writeTokens(out);
            }
            page.page.setContents(stream);
        }
        if(written!=changes.size()||written==0)throw new Convert.Notice("原文位置已变化，请重新打开文件。");
        if(fallback!=null)finishFont();
        doc.save(dest);
    }
}
