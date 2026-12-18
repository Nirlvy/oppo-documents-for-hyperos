package local.oppo;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import java.lang.reflect.*;

public final class Routes {
    static final String TAG="LocalDocs";
    static final String ENUM="andes.oplus.documentsreader.doctools.enumer.Enum";
    static final String HOST="local.oppo.convert";
    public static File base(){return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);}
    public static String basePath(){return base().getAbsolutePath();}
    public static String draftBase(Context c){
        File f=c.getExternalFilesDir(null);
        return (f==null?c.getFilesDir():f).getAbsolutePath()+File.separator;
    }
    static Uri dirUri(File dir){
        File root=Environment.getExternalStorageDirectory();
        String sub="Documents";
        try {
            String p=dir.getCanonicalPath(), stem=root.getCanonicalPath()+"/";
            if(p.startsWith(stem)&&dir.isDirectory())sub=p.substring(stem.length());
        }catch(Exception ignored){}
        return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:"+sub);
    }
    public static Intent folder(String path){
        File f=path==null?base():new File(path);
        if(!f.isDirectory())f=f.getParentFile();
        return new Intent(Intent.ACTION_VIEW).setDataAndType(dirUri(f==null?base():f),DocumentsContract.Document.MIME_TYPE_DIR)
                .setPackage("com.google.android.documentsui").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
    public static void open(Context c,Intent i){
        if(!"oplus.intent.action.filemanager.BROWSER_FILE".equals(i.getAction())){c.startActivity(i);return;}
        openPath(c,i.getStringExtra("CurrentDir"));
    }
    static void openPath(Context c,String path){
        Intent i=folder(path);
        try {c.startActivity(i);}
        catch(Exception first){
            try{c.startActivity(i.setPackage("com.android.documentsui"));}
            catch(Exception second){Toast.makeText(c,"请在系统文件管理中打开此目录",Toast.LENGTH_LONG).show();}
        }
    }
    static Object en(String type,String s)throws Exception{return Class.forName(ENUM+type).getField(s).get(null);}
    static int res(String c,String s)throws Exception{
        Class<?> r=Class.forName(c.equals("g")?Bindings.ICONS:Bindings.COLORS);
        try{return r.getField(s).getInt(null);}
        catch(NoSuchFieldException e){
            if(!s.equals("icon_doc_summary1")&&!s.equals("icon_doc_translation1"))throw e;
            return r.getField(s.substring(0,s.length()-1)).getInt(null);
        }
    }
    static final String[] TITLES={"转换为 Word","转换为 Excel","转换为 PPT","扫描文档","图片转 PDF","PDF 转图片","识别文字","拍照翻译","扫描名片"};
    static final int[] SCAN_MODE={-1,-1,-1,5,-1,-1,19,2,4};
    static final Map<Object,Integer> added=Collections.synchronizedMap(new WeakHashMap<Object,Integer>());
    static Object tile(int n,String id,String icon,String color,String desc)throws Exception {
        Object row=Class.forName(Bindings.TILE).getConstructor(Class.forName(ENUM+"Priority"),Class.forName(ENUM+"Layout"),Class.forName(ENUM+"Id"),int.class,String.class,String.class,int.class)
                .newInstance(en("Priority","PRIORITY_"+id),en("Layout","LAYOUT_CONTENT_MID"),en("Id","ID_"+id),res("g","icon_"+icon),TITLES[n],desc,res("e","color_"+color));
        added.put(row,n);return row;
    }
    public static List<?> extend(List<?> rows,Object way){
        if(rows==null||!(way instanceof Enum)||!"WAY_TOOL".equals(((Enum<?>)way).name()))return rows;
        try{
            List<Object> out=new ArrayList<Object>(rows);
            out.add(tile(0,"CONVERT_TO_WORD","convert_to_word","convert_to_word","提取 PDF 文字"));
            out.add(tile(1,"CONVERT_TO_EXCEL","convert_to_excel","convert_to_excel","按行整理 PDF 文字"));
            out.add(tile(2,"CONVERT_TO_PPT","convert_to_ppt","convert_to_ppt","每页转为一张幻灯片"));
            out.add(tile(4,"EXTRACT_CHART","extract_chart1","extract_chart","可选择多张图片"));
            out.add(tile(5,"TEST_PAPER","doc_summary1","document_summary","逐页导出为 JPG"));
            Class<?> title=Class.forName(Bindings.HEADER);
            Class<?> priority=Class.forName(ENUM+"Priority"),layout=Class.forName(ENUM+"Layout"),id=Class.forName(ENUM+"Id");
            Object pr=en("Priority","PRIORITY_SCAN_TITLE"),ly=en("Layout","LAYOUT_TITLE"),scan=en("Id","ID_SCAN_TITLE");
            if(Bindings.INLINE)
                out.add(title.getConstructor(priority,layout,id,String.class,boolean.class).newInstance(pr,ly,scan,"小米扫一扫",false));
            else
                out.add(title.getConstructor(priority,layout,id,int.class,String.class,boolean.class).newInstance(pr,ly,scan,0,"小米扫一扫",false));
            out.add(tile(3,"SCAN_DOC","scan_document","scan_document","提取表格、PPT"));
            out.add(tile(6,"EXTRACT_FORMULA","intelligent_extraction","extract_formula","提取图片中的文字"));
            out.add(tile(7,"DOC_TRANSLATION","doc_translation1","document_translation","翻译图片中的文字"));
            out.add(tile(8,"SCAN_ID_CARD","scan_idcard","scan_id_card","识别名片信息"));
            return out;
        }catch(Exception e){Log.e(TAG,"tool layout",e);return rows;}
    }
    public static void extendInPlace(ArrayList<Object> rows,Object way){
        List<?> extended=extend(rows,way);
        if(extended!=rows){rows.clear();rows.addAll(extended);}
    }
    public static boolean clicked(Activity a,Object row){
        Integer k=added.get(row);
        if(k==null)return false;
        try{
            if(SCAN_MODE[k]>=0){
                a.startActivity(new Intent("miui.intent.action.scanner").setClassName("com.xiaomi.scanner","com.xiaomi.scanner.app.ScanActivity")
                       .putExtra("extra_intent_module_index",SCAN_MODE[k]));
            }else{
                FragmentManager fm=a.getFragmentManager();
                if(fm.findFragmentByTag(HOST)!=null)return true;
                Picker p=new Picker();Bundle args=new Bundle();args.putInt("action",k);p.setArguments(args);
                fm.beginTransaction().add(p,HOST).commitNow();
            }
        }catch(Exception e){Log.e(TAG,"open tool",e);Toast.makeText(a,"无法启动该工具",Toast.LENGTH_SHORT).show();}
        return true;
    }
    public static final class Picker extends Fragment {
        public Picker(){}
        ProgressDialog busy;
        volatile boolean stopped;
        int action(){return getArguments().getInt("action");}
        public void onCreate(Bundle state){
            super.onCreate(state);
            if(state!=null)return;
            boolean image=action()==4;
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(image?"image/*":"application/pdf").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,image)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(DocumentsContract.EXTRA_INITIAL_URI,dirUri(base()));
            try{startActivityForResult(i,89);}catch(Exception e){
                new Handler(Looper.getMainLooper()).post(()->{if(isAdded()){Toast.makeText(getActivity(),"找不到系统文件选择器",Toast.LENGTH_LONG).show();done();}});
            }
        }
        void done(){if(isAdded())getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();}
        public void onDestroy(){stopped=true;if(busy!=null)busy.dismiss();super.onDestroy();}
        public void onActivityResult(int req,int result,Intent data){
            if(req!=89||result!=Activity.RESULT_OK||data==null){done();return;}
            final ArrayList<Uri> uris=new ArrayList<>();
            if(data.getClipData()!=null){
                ClipData clip=data.getClipData();
                for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());
            }else if(data.getData()!=null)uris.add(data.getData());
            if(uris.size()==0){done();return;}
            for(Uri u:uris)if(u==null||!"content".equals(u.getScheme())){done();return;}
            Activity a=getActivity();int k=action();
            busy=ProgressDialog.show(a,TITLES[k],"正在本机处理…",true,false);
            new Thread(()->{
                try{
                    File f=Convert.run(a.getApplicationContext(),k,uris,()->stopped);
                    a.runOnUiThread(()->finish(a,"已保存","Documents/"+f.getName(),f));
                }catch(Exception|OutOfMemoryError e){
                    Log.e(TAG,"conversion "+k+" "+e.getClass().getSimpleName());
                    String msg=e instanceof Convert.Notice?e.getMessage():"无法读取或写入文件，请检查格式、加密状态和剩余空间。";
                    a.runOnUiThread(()->finish(a,"转换未完成",msg,null));
                }
            },"LocalDocuments").start();
        }
        void finish(Activity a,String title,String message,File f){
            if(stopped||a.isFinishing()||a.isDestroyed())return;
            busy.dismiss();busy=null;done();
            AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(title).setMessage(message).setNegativeButton("关闭",null);
            if(f!=null)b.setPositiveButton("打开文件夹",(d,w)->openPath(a,f.getAbsolutePath()));
            b.show();
        }
    }
}
