import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.value.IntEncodedValue;

/** Derive bindings only from unambiguous, known source and method shapes. Never load APK code. */
final class Inspect {
    static final String ENUM="Landes/oplus/documentsreader/doctools/enumer/Enum";
    static final String IMPL="Landes/oplus/documentsreader/impl/";
    static final String ARGS=ENUM+"Priority;"+ENUM+"Layout;"+ENUM+"Id;";
    static final String STR="Ljava/lang/String;";
    static final String VIEW="Landroid/view/View;";
    static final String LIST="Ljava/util/List;";
    static final String POP="Lcom/coui/appcompat/poplist/";
    static final Properties p=new Properties();
    static boolean modern;

    static void require(boolean ok,String message){
        if(!ok)throw new IllegalStateException(message);
    }
    static void put(String key,String value){
        require(p.putIfAbsent(key,value)==null,"Ambiguous "+key);
    }
    static String need(String key){
        require(p.containsKey(key),"Missing "+key);
        return p.getProperty(key);
    }
    static String className(String key){
        String d=need(key);
        require(d.matches("L[a-zA-Z0-9_$/]+;"),"Unexpected type");
        return d.substring(1,d.length()-1).replace('/','.');
    }
    static void fields(Set<String> names,String list){
        for(String name:list.split(" "))require(names.contains(name),"Missing field "+name);
    }
    static void inspect(ClassDef c){
        String t=c.getType(),src=String.valueOf(c.getSourceFile());
        if(t.startsWith("Llocal/oppo/")||t.startsWith("Lcom/itgsa/opensdk/wm/")||
           t.startsWith("Lcom/oplus/animation/OplusViewSeamless")||t.equals("Lcom/oplus/view/OplusViewBackgroundRenderEffect;")||
           Set.of("Lcom/oplus/os/OplusBuild;","Lcom/oplus/os/OplusUsbEnvironment;",
              "Lcom/oplus/os/storage/OplusStorageVolume;","Lcom/oplus/content/OplusFeatureConfigManager;",
              "Lcom/oplus/util/OplusChangeTextUtil;","Lcom/oplus/util/OplusDarkModeUtil;").contains(t))
            throw new IllegalStateException("Duplicate compatibility class "+t);
        if(src.equals("null")||t.startsWith(ENUM)||t.startsWith(POP)||t.equals("Lcom/yozo/widget/option/ItemData;")){
            Set<String> names=new HashSet<>();
            for(Field f:c.getFields()){
                String name=f.getName();
                names.add(name);
                if(name.equals("icon_convert_to_word"))put("ICONS",t);
                if(name.equals("color_convert_to_word"))put("COLORS",t);
                if(name.equals("oppo_convert_ic_ex_word_15"))put("PDF_ICONS",t);
                if(f.getInitialValue() instanceof IntEncodedValue val){
                    if(name.equals("yozo_ui_pdf_id_quick_option_convert"))put("CONVERT_ID",String.format("0x%08x",val.getValue()));
                    if(name.equals("ic_pdf_edit")&&t.equals("Lcom/yozo/appres/R$drawable;"))put("EDIT_ICON",String.format("0x%08x",val.getValue()));
                    if(name.equals("yozo_ui_object_popwindow_edit_text")&&t.equals("Lcom/yozo/res/string/R$string;"))
                        put("EDIT_LABEL",String.format("0x%08x",val.getValue()));
                }
            }
            if(names.contains("icon_convert_to_word")){
                fields(names,"icon_convert_to_excel icon_convert_to_ppt icon_extract_chart1 icon_scan_document icon_intelligent_extraction icon_scan_idcard");
                for(String s:List.of("icon_doc_summary","icon_doc_translation"))require(names.contains(s)||names.contains(s+"1"),s);
            }
            if(names.contains("color_convert_to_word"))
                fields(names,"color_convert_to_excel color_convert_to_ppt color_extract_chart color_document_summary color_scan_document color_extract_formula color_document_translation color_scan_id_card");
            if(names.contains("oppo_convert_ic_ex_word_15"))fields(names,"oppo_convert_ic_ex_excel_15 oppo_convert_ic_ex_ppt_15");
            if(t.equals("Lcom/yozo/res/string/R$string;"))fields(names,"oppo_convert_pdf2word oppo_convert_pdf2excel oppo_convert_pdf2ppt");
            if(t.equals("Lcom/yozo/widget/option/ItemData;")){
                fields(names,"id groupId resId contentDescriptionRes");
                put("toolbar",t);
            }
            if(t.equals(ENUM+"Layout;"))fields(names,"LAYOUT_CONTENT_MID LAYOUT_TITLE");
            if(t.equals(ENUM+"Way;"))fields(names,"WAY_TOOL");
            if(t.equals(ENUM+"Priority;")||t.equals(ENUM+"Id;")){
                for(String id:"CONVERT_TO_WORD CONVERT_TO_EXCEL CONVERT_TO_PPT EXTRACT_CHART TEST_PAPER SCAN_TITLE SCAN_DOC EXTRACT_FORMULA DOC_TRANSLATION SCAN_ID_CARD".split(" "))
                    fields(names,(t.endsWith("Id;")?"ID_":"PRIORITY_")+id);
            }
            if(modern&&src.equals("PopupListItem.java")&&names.containsAll(List.of("a","g","k"))&&
               !t.contains("$"))put("row",t);
        }
        if(src.equals("DocumentViewHolder.kt")&&!t.contains("$"))put("holder",t);
        if(src.equals("ConvertUtil.kt")&&!t.contains("$"))put("convertUtil",t);
        if(!Set.of("ToolBean.kt","DocToolsManager.kt","ESystemPath.java","OppoConvertManager.java",
            "COUIPopupListWindow.java","AllToolsFragmentViewModel.kt","MainAppHelper.java","PopupListItem.java").contains(src))return;
        Set<String> methods=new HashSet<>();
        for(Method m:c.getMethods()){
            String name=m.getName(),args=String.join("",m.getParameterTypes()),ret=m.getReturnType();
            methods.add(name+"("+args+")"+ret);
            if(src.equals("ToolBean.kt")&&name.equals("<init>")){
                if(args.equals(ARGS+"I"+STR+STR+"I"))put("TILE",t);
                if(args.equals(ARGS+(modern?"":"I")+STR+"Z"))put("HEADER",t);
            }
            if(src.equals("ESystemPath.java")&&name.equals("d")&&args.equals("Landroid/content/Context;")&&ret.equals("V")
                &&AccessFlags.STATIC.isSet(m.getAccessFlags()))put("draft",t);
            if(src.equals("DocToolsManager.kt")&&args.equals("Landroid/content/Context;"+ENUM+"Way;")&&ret.equals(modern?"Ljava/util/ArrayList;":LIST)){
                put("helper",t);put("listMethod",name);
            }
            if(t.equals(IMPL+"ui/AllToolsFragmentViewModel;")&&args.startsWith("Landroidx/activity/ComponentActivity;Landroidx/activity/result/ActivityResultLauncher;I")&&
                m.getParameters().size()==(modern?5:4)&&ret.equals("V")&&!AccessFlags.STATIC.isSet(m.getAccessFlags())){
                put("clickMethod",name);put("clickType",m.getParameterTypes().get(3).toString());
            }
            if(modern&&src.equals("COUIPopupListWindow.java")&&args.equals(LIST+"Z")&&ret.equals("V"))put("window",t);
        }
        if(!modern&&src.equals("OppoConvertManager.java")&&methods.contains("u(Ljava/io/File;"+VIEW+")V")){
            require(methods.contains("p("+LIST+"Landroid/widget/AdapterView;"+VIEW+"IJ)V"),"PDF callback");
            put("manager",t);
        }
        if(!modern&&t.equals(POP+"t$a;")){
            require(methods.containsAll(List.of("D(I)"+t,"C(I)"+t,"K("+STR+")"+t,"x()"+POP+"t;")),"PDF menu");
            put("builder",t);
        }
        if(t.equals("Lcom/yozo/main/MainAppHelper;")){
            String sig="(Lcom/yozo/io/model/FileSaveRequestInfo;Lcom/yozo/io/callback/FileSaveInfoPickCallback;Lcom/yozo/io/callback/PickFolderCase;)V";
            require(methods.contains("legacyExport"+sig)&&methods.contains("lambda$initSubModule$3"+sig),"Save callbacks");
            put("save",t);
        }
    }
    public static void main(String[] args)throws Exception{
        require(Set.of("16","17").contains(args[1]),"New major release needs review");
        put("major",args[1]);modern=args[1].equals("17");
        try(ZipFile z=new ZipFile(args[0])){
            require(z.stream().filter(e->e.getName().matches("classes[0-9]*\\.dex")).count()==8,"DEX layout changed");
            for(int i=1;i<=8;i++){
                var entry=z.getEntry("classes"+(i==1?"":i)+".dex");
                try(InputStream in=z.getInputStream(entry)){
                    var dex=new DexBackedDexFile(Opcodes.forApi(34),in.readAllBytes());
                    for(ClassDef c:dex.getClasses())inspect(c);
                }
            }
        }
        for(String k:(modern?"window row":"manager builder helper holder listMethod").split(" "))need(k);
        for(String k:List.of("draft","clickMethod","toolbar","save","helper","listMethod"))need(k);
        require(need("TILE").equals(need("clickType")),"Click handler item type");
        try(var out=Files.newBufferedWriter(Path.of(args[2]))){p.store(out,"Generated from the verified input");}
        try(var out=Files.newBufferedWriter(Path.of(args[3]))){
            out.write("package local.oppo;\nfinal class Bindings {\n    static final boolean INLINE="+modern+";\n");
            for(String k:List.of("ICONS","COLORS","TILE","HEADER","PDF_ICONS"))
                out.write("    static final String "+k+"=\""+className(k)+"\";\n");
            for(String k:List.of("CONVERT_ID","EDIT_ICON","EDIT_LABEL")){
                require(need(k).matches("0x7f[0-9a-f]{6}"),"Resource ID");
                out.write("    static final int "+k+"="+need(k)+";\n");
            }
            out.write("}\n");
        }
    }
}
