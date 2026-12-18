package local.oppo;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.util.Log;
import android.widget.Toast;
import android.widget.PopupWindow;
import android.widget.AdapterView.OnItemClickListener;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;
import java.io.File;

public final class PdfEntry {
    private static final int EDIT=0x00ddca51;
    static final class Target {
        final WeakReference<Activity> a;
        final Uri file;
        final int kind;
        WeakReference<PopupWindow> popup;
        Target(Activity a,Uri u,int k){this.a=new WeakReference<>(a);file=u;kind=k;}
    }
    static final Map<Object,Target> slots=Collections.synchronizedMap(new WeakHashMap<Object,Target>());
    static Activity unwrap(View v){
        Context c=v.getContext();
        for(int n=0;n<10;n++){
            if(c instanceof Activity)return (Activity)c;
            if(!(c instanceof ContextWrapper))break;
            c=((ContextWrapper)c).getBaseContext();
        }
        return null;
    }
    static boolean live(Activity a){return a!=null&&!a.isDestroyed()&&!a.isFinishing();}
    static Object method(Activity a,String name){
        try{return a.getClass().getMethod(name).invoke(a);}catch(Exception e){return null;}
    }
    static Uri source(Activity a,File preferred){
        if(preferred!=null&&preferred.isFile()&&preferred.canRead())return Uri.fromFile(preferred);
        for(String key:new String[]{"getOpenFilePath","getFilePath","getOriginFilePath"}){
            Object s=method(a,key);
            if(!(s instanceof String))continue;
            File file=new File((String)s);
            if(file.isAbsolute()&&file.isFile()&&file.canRead())return Uri.fromFile(file);
        }
        Uri uri=a.getIntent().getData();
        return uri!=null&&"content".equals(uri.getScheme())?uri:null;
    }
    public static void addConversions(List<Object> items,File file,View anchor){
        Activity a=unwrap(anchor);
        if(!live(a))return;
        try{
            Uri u=source(a,file);if(u==null)return;
            String[] types={"word","excel","ppt"};
            ArrayList<Object> local=new ArrayList<>();
            for(int i=0;i<3;i++){
                int icon=Class.forName(Bindings.PDF_ICONS).getField("oppo_convert_ic_ex_"+types[i]+"_15").getInt(null);
                int label=Class.forName("com.yozo.res.string.R$string").getField("oppo_convert_pdf2"+types[i]).getInt(null);
                Object item;
                if(Bindings.INLINE){
                    // 17.x builds the final image row directly. Keep its styling and accessibility flags.
                    Object image=items.get(items.size()-1);
                    Class<?> cls=image.getClass();
                    item=cls.getConstructor().newInstance();
                    for(Field f:cls.getFields()){
                        if(!Modifier.isStatic(f.getModifiers())&&!Modifier.isFinal(f.getModifiers()))f.set(item,f.get(image));
                    }
                    cls.getField("a").setInt(item,900+i);
                    cls.getField("g").setInt(item,icon);
                    cls.getField("k").set(item,a.getString(label));
                }else{
                    Class<?> cls=Class.forName("com.coui.appcompat.poplist.t$a");
                    Object b=cls.getConstructor().newInstance();
                    cls.getMethod("D",int.class).invoke(b,900+i);
                    cls.getMethod("C",int.class).invoke(b,icon);
                    cls.getMethod("K",String.class).invoke(b,a.getString(label));
                    item=cls.getMethod("x").invoke(b);
                }
                local.add(item);slots.put(item,new Target(a,u,i));
            }
            items.addAll(0,local);
        }catch(Exception e){Log.e(Routes.TAG,"PDF choices",e);}
    }
    public static void bindPopup(List<?> items,PopupWindow popup){
        for(Object row:items){
            Target t=slots.get(row);if(t!=null)t.popup=new WeakReference<>(popup);
        }
    }
    public static OnItemClickListener wrap(List<?> items,PopupWindow popup,OnItemClickListener original){
        bindPopup(items,popup);
        return (parent,view,pos,id)->{
            if(!convert(items,pos))original.onItemClick(parent,view,pos,id);
        };
    }
    public static boolean convert(List<?> items,int pos){
        if(pos<0||pos>=items.size())return false;
        Target t=slots.get(items.get(pos));if(t==null)return false;
        PopupWindow popup=t.popup!=null?t.popup.get():null;
        if(popup!=null&&popup.isShowing())popup.dismiss();
        Activity a=t.a.get();if(!live(a))return true;
        ProgressDialog wait=ProgressDialog.show(a,Routes.TITLES[t.kind],"正在转换当前 PDF…",true,false);
        new Thread(()->{
            try{
                File out=Convert.run(a.getApplicationContext(),t.kind,Collections.singletonList(t.file),()->!live(a));
                a.runOnUiThread(()->{if(live(a)){wait.dismiss();saved(a,out);}});
            }catch(Exception|OutOfMemoryError e){
                String msg=e instanceof Convert.Notice?e.getMessage():"无法转换当前 PDF，请检查文件是否加密或损坏。";
                a.runOnUiThread(()->{if(live(a)){wait.dismiss();message(a,"转换未完成",msg);}});
            }
        },"ReaderConversion").start();
        return true;
    }
    static void message(Activity a,String title,String text){
        new AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("知道了",null).show();
    }
    static void saved(Activity a,File out){
        new AlertDialog.Builder(a).setTitle("已保存").setMessage("Documents/"+out.getName())
            .setNegativeButton("关闭",null).setPositiveButton("打开文件夹",(d,w)->Routes.openPath(a,out.getAbsolutePath())).show();
    }
    static int field(Object item,String key,int val,boolean set)throws Exception{
        Field f=item.getClass().getDeclaredField(key);f.setAccessible(true);
        if(set)f.setInt(item,val);
        return f.getInt(item);
    }
    public static void addFloatingEdit(List<Object> items,int id,View toolbar){
        if(id!=Bindings.CONVERT_ID || items.isEmpty())return;
        try{
            Class<?> cls=items.get(items.size()-1).getClass();
            Object item=cls.getConstructor().newInstance();
            cls.getField("a").setInt(item,EDIT);
            cls.getField("b").set(item,toolbar.getContext().getDrawable(Bindings.EDIT_ICON));
            cls.getField("c").set(item,toolbar.getContext().getString(Bindings.EDIT_LABEL));
            items.add(item);
        }catch(Exception e){Log.e(Routes.TAG,"Floating PDF toolbar",e);}
    }
    public static void addEdit(List<Object> items){
        try{
            for(int i=0;i<items.size();i++){
                Object old=items.get(i);
                if(field(old,"id",0,false)!=Bindings.CONVERT_ID)continue;
                Constructor<?> ctor=old.getClass().getDeclaredConstructor();ctor.setAccessible(true);
                Object item=ctor.newInstance();
                field(item,"id",EDIT,true);
                field(item,"groupId",field(old,"groupId",0,false),true);
                field(item,"resId",Bindings.EDIT_ICON,true);
                field(item,"contentDescriptionRes",Bindings.EDIT_LABEL,true);
                items.add(i+1,item);break;
            }
        }catch(Exception e){Log.e(Routes.TAG,"PDF toolbar",e);}
    }
    public static boolean edit(View v){
        if(v.getId()!=EDIT)return false;
        Activity a=unwrap(v);
        if(!live(a))return true;
        Uri uri=source(a,null);
        if(uri==null){Toast.makeText(a,"请先把 PDF 保存到手机",Toast.LENGTH_LONG).show();return true;}
        Object p=method(a,"getCurrentPage");
        new PdfEdit(a,uri,p instanceof Integer?(Integer)p:0).show();
        return true;
    }
}
