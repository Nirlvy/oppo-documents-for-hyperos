package local.oppo;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import static local.oppo.PdfEntry.*;

final class PdfEdit implements Application.ActivityLifecycleCallbacks {
    final Activity a;
    final Context c;
    final Uri uri;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final HashMap<Long,String> changes=new HashMap<>();
    final ArrayList<PdfText.Run> visible=new ArrayList<>();
    List<PdfText.Run> rows=Collections.emptyList();
    int index,count;
    volatile boolean gone;
    boolean busy;
    String name;
    File snapshot;
    PdfText source;
    AlertDialog dialog;
    Button prev,next,save;
    TextView position,summary,empty;
    ListView list;
    EditText search;
    final ArrayList<String> labels=new ArrayList<>();
    ArrayAdapter<String> adapter;
    PdfEdit(Activity activity,Uri uri,int current){
        this.uri=uri;a=activity;c=a.getApplicationContext();index=Math.max(current,0);
    }
    int dp(int n){return Math.round(a.getResources().getDisplayMetrics().density*n);}
    TextView text(String s,int size){
        TextView v=new TextView(a);v.setText(s);v.setTextSize(size);return v;
    }
    Button btn(String s,View.OnClickListener listener){
        Button b=new Button(a,null,android.R.attr.borderlessButtonStyle);b.setText(s);b.setOnClickListener(listener);return b;
    }
    void show(){
        a.getApplication().registerActivityLifecycleCallbacks(this);
        LinearLayout panel=new LinearLayout(a);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18),dp(16),dp(18),0);
        TextView title=text("编辑文字",21);title.setTypeface(Typeface.DEFAULT_BOLD);panel.addView(title);
        summary=text("正在读取 PDF…",13);summary.setPadding(0,dp(5),0,dp(4));panel.addView(summary);
        LinearLayout nav=new LinearLayout(a);nav.setGravity(Gravity.CENTER_VERTICAL);
        prev=btn("上一页",v->page(index-1));next=btn("下一页",v->page(index+1));
        position=text("…",15);position.setGravity(Gravity.CENTER);position.setOnClickListener(v->jump());
        nav.addView(prev);nav.addView(position,new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(next);
        panel.addView(nav);
        search=new EditText(a);search.setSingleLine();search.setHint("查找本页文字");search.setTextSize(15);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|0x1000000);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int j){}
            public void onTextChanged(CharSequence s,int i,int n,int j){}
            public void afterTextChanged(Editable s){if(!busy)filter();}
        });
        panel.addView(search);
        FrameLayout frame=new FrameLayout(a);
        list=new ListView(a);adapter=new ArrayAdapter<String>(a,android.R.layout.simple_list_item_1,labels);
        list.setAdapter(adapter);list.setOnItemClickListener((l,v,i,id)->replace(visible.get(i)));
        empty=text("",15);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(8),0,dp(8),0);
        frame.addView(list,-1,-1);frame.addView(empty,-1,-1);list.setEmptyView(empty);
        int h=Math.min(dp(330),Math.max(dp(95),a.getResources().getDisplayMetrics().heightPixels-dp(410)));
        panel.addView(frame,new LinearLayout.LayoutParams(-1,h,1f));
        panel.setFocusableInTouchMode(true);panel.requestFocus();
        dialog=new AlertDialog.Builder(a).setView(panel).setNegativeButton("取消",null).setPositiveButton("保存副本",null).create();
        dialog.setCanceledOnTouchOutside(false);dialog.setOnDismissListener(d->dispose());
        dialog.setOnKeyListener((d,key,e)->{
            if(key==KeyEvent.KEYCODE_BACK&&e.getAction()==KeyEvent.ACTION_UP){leave();return true;}
            return key==KeyEvent.KEYCODE_BACK;
        });
        dialog.show();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.getButton(-2).setOnClickListener(v->leave());save=dialog.getButton(-1);save.setOnClickListener(v->save());
        loading("正在读取 PDF…");
        worker.execute(()->{
            try{
                name=Convert.name(c.getContentResolver(),uri);
                snapshot=File.createTempFile("pdf-source-",".pdf",c.getCacheDir());
                try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new BufferedOutputStream(new FileOutputStream(snapshot))){
                    byte[] buf=new byte[65536];long length=0;int n;
                    while((n=in.read(buf))!=-1){
                        if(gone)return;
                        if((length+=n)>256L*1024*1024)throw new Convert.Notice("请使用不超过 256 MB 的 PDF。");
                        out.write(buf,0,n);
                    }
                }
                source=new PdfText(c,snapshot);count=source.count;
                read(Math.min(index,count-1));
            }catch(Exception|LinkageError|OutOfMemoryError e){failed(e,false);}
        });
    }
    boolean active(){return !gone&&live(a);}
    void loading(String s){
        busy=true;save.setEnabled(false);prev.setEnabled(false);next.setEnabled(false);position.setEnabled(false);
        search.setEnabled(false);list.setEnabled(false);summary.setText(s);empty.setText(s);
    }
    void read(int i)throws Exception{
        final List<PdfText.Run> r=source.readPage(i).runs;
        a.runOnUiThread(()->{
            if(!active())return;
            index=i;rows=r;search.setText("");list.setSelection(0);refresh();
        });
    }
    void refresh(){
        busy=false;search.setEnabled(true);list.setEnabled(true);
        position.setText("第 "+(index+1)+" / "+count+" 页");position.setEnabled(count>1);
        prev.setEnabled(index>0);next.setEnabled(index+1<count);
        save.setEnabled(!changes.isEmpty());
        summary.setText(changes.isEmpty()?"点选文字修改，保存时保留原件":"已修改 "+changes.size()+" 处，保存到 Documents");
        filter();
    }
    void filter(){
        String term=search.getText().toString().toLowerCase(Locale.ROOT).trim();
        visible.clear();labels.clear();
        for(PdfText.Run r:rows){
            String change=changes.get(r.id());String s=change==null?r.initial:change;
            if(!term.isEmpty()&&!s.toLowerCase(Locale.ROOT).contains(term)&&!r.initial.toLowerCase(Locale.ROOT).contains(term))continue;
            visible.add(r);labels.add(change==null?s:s.isEmpty()?"已删除 · "+r.initial:"已改 · "+s);
        }
        empty.setText(rows.isEmpty()?"本页没有可直接修改的文字。\n扫描图片、轮廓字及部分特殊字体暂不支持。":"本页没有匹配的文字");
        adapter.notifyDataSetChanged();
    }
    void page(int i){
        if(busy||i<0||i>=count)return;
        loading("正在读取第 "+(i+1)+" 页…");
        worker.execute(()->{try{read(i);}catch(Exception|LinkageError|OutOfMemoryError e){failed(e,false);}});
    }
    void jump(){
        if(busy||count<2)return;
        EditText v=new EditText(a);v.setInputType(InputType.TYPE_CLASS_NUMBER);v.setHint("1 – "+count);
        new AlertDialog.Builder(a).setTitle("跳到指定页").setView(v).setNegativeButton("取消",null)
            .setPositiveButton("前往",(d,w)->{try{page(Integer.parseInt(v.getText().toString())-1);}catch(Exception ignored){}}).show();
    }
    void replace(PdfText.Run r){
        if(busy)return;
        LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(20),dp(8),dp(20),0);
        TextView orig=text("原文  "+r.initial,14);orig.setMaxLines(3);orig.setEllipsize(TextUtils.TruncateAt.END);content.addView(orig);
        EditText field=new EditText(a);
        field.setMinLines(1);field.setMaxLines(5);field.setHint("留空可删除本段");field.setTextSize(18);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(0x1000000);field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4096)});
        field.setText(changes.containsKey(r.id())?changes.get(r.id()):r.initial);
        field.setSelectAllOnFocus(true);content.addView(field);
        content.addView(text("保留原位置，较长的文字会横向缩放。",13));
        AlertDialog d=new AlertDialog.Builder(a).setTitle("修改文字").setView(content).setNegativeButton("取消",null)
            .setNeutralButton("恢复原文",(x,w)->{changes.remove(r.id());refresh();})
            .setPositiveButton("应用",null).create();
        d.show();
        d.getButton(-1).setOnClickListener(v->{
            String t=field.getText().toString();
            if(t.contains("\n")||t.contains("\r")||t.contains("\t")){field.setError("请在同一行内修改");return;}
            if(t.equals(r.initial))changes.remove(r.id());else changes.put(r.id(),t);
            d.dismiss();refresh();
        });
        field.requestFocus();field.selectAll();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        field.postDelayed(()->{
            if(active()&&d.isShowing()&&field.hasFocus())a.getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        },160);
    }
    void leave(){
        if(changes.isEmpty()){dialog.dismiss();return;}
        if(busy)return;
        new AlertDialog.Builder(a).setTitle("放弃这次修改？").setNegativeButton("继续编辑",null).setPositiveButton("放弃",(d,w)->dialog.dismiss()).show();
    }
    void failed(Throwable e,boolean saving){
        StackTraceElement[] stack=e.getStackTrace();
        Log.w(Routes.TAG,(saving?"save ":"open ")+e.getClass().getSimpleName()+" "+(stack.length==0?"":stack[0].toString()));
        final String msg=e instanceof Convert.Notice?e.getMessage():e.getClass().getSimpleName().contains("Password")?"暂不支持加密 PDF。":
            saving?"无法写入这份 PDF，请检查文件和存储空间。":"无法读取可编辑文字，请检查 PDF 格式及加密状态。";
        a.runOnUiThread(()->{
            if(!active())return;
            if(saving)refresh();else dialog.dismiss();
            message(a,saving?"副本未保存":"无法编辑",msg);
        });
    }
    void save(){
        if(busy||changes.isEmpty())return;
        loading("正在保存并检查副本…");
        Map<Long,String> todo=new HashMap<>(changes);
        worker.execute(()->{
            File temp=null;
            try{
                File dir=Routes.base();if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
                temp=File.createTempFile(".pdf-edit-",".part",dir);
                try(PdfText fresh=new PdfText(c,snapshot)){fresh.save(todo,temp);}
                try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer rendered=new PdfRenderer(fd)){
                    if(rendered.getPageCount()!=count)throw new IOException();
                    Set<Integer> pages=new HashSet<>();for(long key:todo.keySet())pages.add((int)(key>>>32));
                    for(int i:pages)try(PdfRenderer.Page page=rendered.openPage(i)){if(page.getWidth()<=0)throw new IOException();}
                }
                if(!active())return;
                final File result;
                synchronized(Convert.class){
                    result=Convert.unique(dir,name+"-已编辑",".pdf");
                    Files.move(temp.toPath(),result.toPath());
                }
                try{MediaScannerConnection.scanFile(c,new String[]{result.getAbsolutePath()},new String[]{"application/pdf"},null);}catch(Exception ignored){}
                a.runOnUiThread(()->{if(active()){dialog.dismiss();saved(a,result);}});
            }catch(Exception|LinkageError|OutOfMemoryError e){failed(e,true);}
            finally{if(temp!=null)temp.delete();}
        });
    }
    public void onActivityCreated(Activity activity,Bundle b){}
    public void onActivityStarted(Activity activity){}
    public void onActivityResumed(Activity activity){}
    public void onActivityPaused(Activity activity){}
    public void onActivityStopped(Activity activity){}
    public void onActivitySaveInstanceState(Activity activity,Bundle b){}
    public void onActivityDestroyed(Activity activity){if(activity==a)dispose();}
    void dispose(){
        if(gone)return;gone=true;
        a.getApplication().unregisterActivityLifecycleCallbacks(this);
        worker.execute(()->{
            if(source!=null)try{source.close();}catch(IOException ignored){}
            if(snapshot!=null)snapshot.delete();
        });worker.shutdown();
    }
}
