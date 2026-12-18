import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.instruction.formats.*;
import org.jf.dexlib2.iface.reference.*;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.reference.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.rewriter.*;
import org.jf.dexlib2.builder.*;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.writer.pool.DexPool;
import static org.jf.dexlib2.Opcode.*;
class OppoPatch {
 static int changes,paths,save,folders,tools,pdf,drafts,removedVault;
 static final Properties profile=new Properties();
 static String manager="Lx9/g;",draftClass="Lll/b;",holder="Lmp/d;",helper="Lmm/a;";
 static boolean inline;
 static final String LISTENER="Landroid/widget/AdapterView$OnItemClickListener;", POPUP="Landroid/widget/PopupWindow;";
 static final String VM="Landes/oplus/documentsreader/impl/ui/AllToolsFragmentViewModel";
 static int uniqueCall(MutableMethodImplementation b,String owner,String signature){
   int found=-1,index=0;
   for(var op:b.getInstructions()){
      if(op instanceof ReferenceInstruction ri && ri.getReference() instanceof MethodReference r &&
         r.getDefiningClass().equals(owner)&&signature.equals("("+String.join("",r.getParameterTypes())+")"+r.getReturnType())){
         if(found!=-1)throw new AssertionError("Ambiguous call "+owner+signature);
         found=index;
      }
      index++;
   }
   if(found<0)throw new AssertionError("Missing call "+owner+signature);
   return found;
 }
 static void checkArgs(MutableMethodImplementation b,int index,int... expected){
   if(!(b.getInstructions().get(index) instanceof Instruction35c c))throw new AssertionError("Unexpected call type");
   int[] args={c.getRegisterC(),c.getRegisterD(),c.getRegisterE(),c.getRegisterF(),c.getRegisterG()};
   if(c.getRegisterCount()!=expected.length||!Arrays.equals(Arrays.copyOf(args,expected.length),expected))
      throw new AssertionError("Changed call registers "+index);
 }
 static ImmutableMethodReference pdfRef(String name,String ret,String... types){
   return new ImmutableMethodReference("Llocal/oppo/PdfEntry;",name,Arrays.asList(types),ret);
 }
 static int lastCall(MutableMethodImplementation b,String owner,String method){
   var ops=b.getInstructions();
   for(int i=ops.size()-1;i>=0;i--){
     if(ops.get(i) instanceof ReferenceInstruction ri && ri.getReference() instanceof MethodReference r &&
        r.getDefiningClass().equals(owner)&&r.getName().equals(method))return i;
   }
   throw new AssertionError(method);
 }
 static final String ROUTE="Llocal/oppo/Routes;", STRING="Ljava/lang/String;", OBJECT="Ljava/lang/Object;", LIST="Ljava/util/List;", INTENT="Landroid/content/Intent;", CTX="Landroid/content/Context;";
 static ImmutableMethodReference ref(String name,String ret,String... types){
   return new ImmutableMethodReference(ROUTE,name,Arrays.asList(types),ret);
 }
 static Method change(Method m){
   var body=m.getImplementation();if(body==null)return m;
   String owner=m.getDefiningClass(), name=m.getName();
   int regs=body.getRegisterCount();
   MethodImplementation out=null;
   if(!inline && owner.equals(manager)&&name.equals("u")){
      var b=new MutableMethodImplementation(body);
      if(regs!=8)throw new AssertionError();
      int i=lastCall(b,LIST,"add");
      checkArgs(b,i,0,1);
      b.addInstruction(i+1,new BuilderInstruction35c(INVOKE_STATIC,3,0,6,7,0,0,
         pdfRef("addConversions","V",LIST,"Ljava/io/File;","Landroid/view/View;")));
      int popup=uniqueCall(b,"Lcom/coui/appcompat/poplist/g;","(Landroid/view/View;Z)V");
      checkArgs(b,popup,1,7,2);
      b.addInstruction(popup,new BuilderInstruction35c(INVOKE_STATIC,2,0,1,0,0,0,
         pdfRef("bindPopup","V",LIST,"Landroid/widget/PopupWindow;")));
      out=b;pdf++;
   }else if(!inline && owner.equals(manager) && name.equals("p")){
      var b=new MutableMethodImplementation(body);
      if(regs!=7)throw new AssertionError();
      var orig=b.newLabelForIndex(0);
      // The unused AdapterView item-id parameter occupies v5/v6.
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,2,1,4,0,0,0,pdfRef("convert","Z",LIST,"I")));
      b.addInstruction(1,new BuilderInstruction11x(MOVE_RESULT,5));
      b.addInstruction(2,new BuilderInstruction21t(IF_EQZ,5,orig));
      b.addInstruction(3,new BuilderInstruction10x(RETURN_VOID));out=b;pdf++;
   }else if(inline && owner.equals("Lcom/yozo/widget/option/OptionView;")&&name.equals("setupQuickOptionContainerItemsFloating")){
      var b=new MutableMethodImplementation(body);
      if(regs!=12 || !String.join("",m.getParameterTypes()).equals("I"))throw new AssertionError("Floating toolbar changed");
      int i=uniqueCall(b,"Ljava/util/ArrayList;","(Ljava/lang/Object;)Z");
      checkArgs(b,i,0,7);
      if(b.getInstructions().get(i+1).getOpcode()!=ADD_INT_LIT8)throw new AssertionError("Unexpected toolbar loop");
      b.addInstruction(i+1,new BuilderInstruction35c(INVOKE_STATIC,3,0,8,10,0,0,
         pdfRef("addFloatingEdit","V",LIST,"I","Landroid/view/View;")));
      out=b;pdf++;
   }else if(owner.equals("Lcom/yozo/widget/option/QuickOptionAdapter;")&&name.equals("setItemData")&&m.getParameters().size()==2){
      var b=new MutableMethodImplementation(body);
      int i=lastCall(b,"Ljava/util/ArrayList;","addAll");
      if(!(b.getInstructions().get(i) instanceof Instruction35c call)||call.getRegisterD()!=0)throw new AssertionError("Toolbar list moved");
      b.addInstruction(i,new BuilderInstruction35c(INVOKE_STATIC,1,0,0,0,0,0,pdfRef("addEdit","V",LIST)));
      out=b;pdf++;
   }else if(owner.equals("Lcom/yozo/pdf/ViewControllerPdf$PdfReadQuickOption;")&&name.equals("onQuickOptionClicked")){
      var b=new MutableMethodImplementation(body);
      if(regs!=(inline?16:6))throw new AssertionError("PDF click layout");
      if(inline){
         // 17.x inlines the whole picker, including its click listener, into this method.
         String window=profile.getProperty("window");
         int rows=uniqueCall(b,window,"(Ljava/util/List;Z)V");
         checkArgs(b,rows,7,6,3);
         int file=lastCall(b,"Lcom/yozo/pdf/PDFPhoneActivity;","requireCurrentFile");
         if(file>=rows||b.getInstructions().get(file+1).getOpcode()!=MOVE_RESULT_OBJECT ||
            ((OneRegisterInstruction)b.getInstructions().get(file+1)).getRegisterA()!=14)
            throw new AssertionError("PDF file moved");
         b.addInstruction(rows,new BuilderInstruction35c(INVOKE_STATIC,3,6,14,15,0,0,
            pdfRef("addConversions","V",LIST,"Ljava/io/File;","Landroid/view/View;")));
         int click=uniqueCall(b,window,"("+LISTENER+")V");
         checkArgs(b,click,7,3);
         b.addInstruction(click,new BuilderInstruction35c(INVOKE_STATIC,3,6,7,3,0,0,pdfRef("wrap",LISTENER,LIST,POPUP,LISTENER)));
         b.addInstruction(click+1,new BuilderInstruction11x(MOVE_RESULT_OBJECT,3));
         pdf+=2;
      }
      var orig=b.newLabelForIndex(0);
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,1,regs-1,0,0,0,0,pdfRef("edit","Z","Landroid/view/View;")));
      b.addInstruction(1,new BuilderInstruction11x(MOVE_RESULT,0));
      b.addInstruction(2,new BuilderInstruction21t(IF_EQZ,0,orig));
      b.addInstruction(3,new BuilderInstruction10x(RETURN_VOID));out=b;pdf++;
   }else if((owner.equals("Lcom/yozo/oplus/SDK$Convert;") && name.equals("getConvertDestFolder"))||
       (owner.equals("Lcom/yozo/utils/FileUtil;") && name.equals("getDocumentFolderForPdf"))){
      boolean file=m.getReturnType().equals("Ljava/io/File;");
      if(!file&&!m.getReturnType().equals(STRING))throw new AssertionError();
      out=new ImmutableMethodImplementation(regs,List.of(
         new ImmutableInstruction35c(INVOKE_STATIC,0,0,0,0,0,0,ref(file?"base":"basePath",m.getReturnType())),
         new ImmutableInstruction11x(MOVE_RESULT_OBJECT,0),new ImmutableInstruction11x(RETURN_OBJECT,0)),null,null);
      paths++;
   }else if(inline && owner.equals(VM+"$loadToolsData$1;")&&name.equals("invokeSuspend")){
      var b=new MutableMethodImplementation(body);
      int i=uniqueCall(b,"Landes/oplus/documentsreader/impl/helper/ToolDataHelper;",
         "(Landroid/content/Context;Landes/oplus/documentsreader/doctools/enumer/EnumWay;Z)Ljava/util/ArrayList;");
      checkArgs(b,i,0,1,2);
      if(regs!=5||b.getInstructions().get(i+1).getOpcode()!=MOVE_RESULT_OBJECT||
         ((OneRegisterInstruction)b.getInstructions().get(i+1)).getRegisterA()!=0)throw new AssertionError("Tool list moved");
      b.addInstruction(i+2,new BuilderInstruction35c(INVOKE_STATIC,2,0,1,0,0,0,ref("extendInPlace","V","Ljava/util/ArrayList;",OBJECT)));
      out=b;tools++;
   }else if(owner.equals(helper) && name.equals(profile.getProperty("listMethod","x")) &&
            m.getReturnType().equals(inline?"Ljava/util/ArrayList;":LIST)){
      var b=new MutableMethodImplementation(body);
      int i=b.getInstructions().size()-1;
      if(regs!=3 || b.getInstructions().get(i).getOpcode()!=RETURN_OBJECT ||
         ((OneRegisterInstruction)b.getInstructions().get(i)).getRegisterA()!=0)throw new AssertionError();
      if(inline){
         // The launcher's Tools tab uses DocToolsManager independently of AllToolsFragment.
         b.addInstruction(i,new BuilderInstruction35c(INVOKE_STATIC,2,0,2,0,0,0,
             ref("extendInPlace","V","Ljava/util/ArrayList;",OBJECT)));
      }else{
         b.addInstruction(i++,new BuilderInstruction35c(INVOKE_STATIC,2,0,2,0,0,0,ref("extend",LIST,LIST,OBJECT)));
         b.addInstruction(i,new BuilderInstruction11x(MOVE_RESULT_OBJECT,0));
      }
      out=b;tools++;
   }else if((owner.startsWith("Landes/oplus/documentsreader/launcher/fragment/FolderTabFragment$") &&
            String.join("",m.getParameterTypes()).equals("Landroid/widget/LinearLayout;")) ||
            (owner.endsWith("/launcher/viewmodel/MainActivityViewModel;")&&
             String.join("",m.getParameterTypes()).equals("I"+LIST))){
      var b=new MutableMethodImplementation(body);
      boolean label=false,icon=false;
      for(int j=0;j<b.getInstructions().size();j++){
         var op=b.getInstructions().get(j);
         if(!(op instanceof ReferenceInstruction ri))continue;
         if(ri.getReference() instanceof FieldReference f){
            if(f.getName().equals("string_encrypt_menu"))label=true;
            if(label&&f.getName().equals("ic_encrypt_category"))icon=true;
         }
         if(label&&ri.getReference() instanceof MethodReference r && r.getDefiningClass().equals("Ljava/util/ArrayList;")&&r.getName().equals("add")){
            if(!icon||!(b.getInstructions().get(j+1) instanceof ReferenceInstruction next)||
               !(next.getReference() instanceof MethodReference following)||
               !following.getDefiningClass().endsWith("/launcher/utils/RecycleBinStartHelper;"))
               throw new AssertionError("Vault menu layout changed");
            // Drop just this list insertion. Keep the recycle row, document storage and encryption intact.
            b.replaceInstruction(j,new BuilderInstruction10x(NOP));
            out=b;removedVault++;break;
         }
      }
   }else if(owner.equals(VM+";") && name.equals(profile.getProperty("clickMethod","M"))){
      var b=new MutableMethodImplementation(body);
      if(regs!=(inline?12:8) || m.getParameters().size()!=(inline?5:4)) throw new AssertionError();
      var orig=b.newLabelForIndex(0);
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,2,inline?7:4,inline?10:7,0,0,0,ref("clicked","Z","Landroid/app/Activity;",OBJECT)));
      b.addInstruction(1,new BuilderInstruction11x(MOVE_RESULT,0));
      b.addInstruction(2,new BuilderInstruction21t(IF_EQZ,0,orig));
      b.addInstruction(3,new BuilderInstruction10x(RETURN_VOID));out=b;tools++;
   }else if(owner.equals("Lcom/yozo/oplus/SDK$FileManager;")&&name.equals("requireSpecifiedPathIntent")){
      out=new ImmutableMethodImplementation(1,List.of(
        new ImmutableInstruction35c(INVOKE_STATIC,1,0,0,0,0,0,ref("folder",INTENT,STRING)),
        new ImmutableInstruction11x(MOVE_RESULT_OBJECT,0),new ImmutableInstruction11x(RETURN_OBJECT,0)),null,null);folders++;
   }else if(owner.equals("Lcom/yozo/main/MainAppHelper;") && name.equals("lambda$initSubModule$3")){
      // Use the SDK's own save sheet instead of ColorOS ShareActivity.
      var target=new ImmutableMethodReference(owner,"legacyExport",m.getParameterTypes(),"V");
      if(m.getParameters().size()!=3 || !m.getReturnType().equals("V"))throw new AssertionError();
      out=new ImmutableMethodImplementation(3,List.of(new ImmutableInstruction35c(INVOKE_STATIC,3,0,1,2,0,0,target),new ImmutableInstruction10x(RETURN_VOID)),null,null);
      save++;
   }else{
     var ins=new ArrayList<Instruction>();boolean hasBrowser=false,hasDocs=false,photo=false;
     for(var op:body.getInstructions()){
       ins.add(op);
       if(op instanceof ReferenceInstruction ri){
        if(ri.getReference() instanceof StringReference s){
           String v=s.getString();
           if(v.equals("oplus.intent.action.filemanager.BROWSER_FILE"))hasBrowser=true;
           if(v.contains("My Documents"))hasDocs=true;
        }else if(ri.getReference() instanceof FieldReference f && f.getName().equals("DIRECTORY_PICTURES"))photo=true;
       }
     }
     boolean draft=owner.equals(draftClass)&&name.equals("d")&&regs==10;
     if(!(hasBrowser||hasDocs||draft||owner.contains("RecycleBinStore$_recycleBinDir$")||owner.contains("/sharedb/database/AppDatabase;")||
          owner.equals("Lcom/yozo/architecture/ArchCore;")||owner.contains("/yozo/office/filelist/data/FileMyDocumentViewModel;")||
          owner.endsWith("/yozo/io/tools/PathConstants;")||owner.endsWith("/yozo/architecture/tools/PathConstants;")))return m;
     boolean changed=false;
     for(int j=0;j<ins.size();j++){
       var op=ins.get(j);
       if(!(op instanceof ReferenceInstruction ri))continue;
       if(ri.getReference() instanceof StringReference sr){
          String v=sr.getString(), nv=v;
          if(!photo && v.contains("My Documents"))nv=v.replace("My Documents","Documents");
          if(v.equals(".DocRecycleBin")&&owner.contains("$_recycleBinDir$"))nv="Documents/.DocRecycleBin";
          if(v.equals("/.fileMOShare/LabelShareDb"))nv="/Documents"+v;
          if(v.equals("/Oppo/MyDocuments/"))nv="/Documents/";
          if(v.equals(".Docs") && owner.endsWith("/ArchCore;"))nv="Documents/.Docs";
          if(owner.endsWith("/PathConstants;")&&(v.equals("/ MyDocuments")||v.equals("/ 我的文件")))nv="/Documents";
          if(!nv.equals(v)){
            int reg=((OneRegisterInstruction)op).getRegisterA();
            var value=new ImmutableStringReference(nv);
            ins.set(j,op.getOpcode()==CONST_STRING_JUMBO?new ImmutableInstruction31c(CONST_STRING_JUMBO,reg,value):new ImmutableInstruction21c(CONST_STRING,reg,value));
            changed=true;paths++;
          }
       }else if(draft && ri.getReference() instanceof MethodReference mr && mr.getName().equals("getOppoDocsPath")){
            drafts++;
            ins.set(j,new ImmutableInstruction35c(INVOKE_STATIC,1,9,0,0,0,0,ref("draftBase",STRING,CTX)));
            changed=true;paths++;
       }else if(hasBrowser && op instanceof Instruction35c call && ri.getReference() instanceof MethodReference mr && mr.getName().equals("startActivity")&&call.getRegisterCount()==2){
            if(!String.join("",mr.getParameterTypes()).equals(INTENT))throw new AssertionError("Unexpected browser intent");
            System.out.println("File browser "+owner+"."+name+" via "+mr.getDefiningClass());
            ins.set(j,new ImmutableInstruction35c(INVOKE_STATIC,2,call.getRegisterC(),call.getRegisterD(),0,0,0,ref("open","V",CTX,INTENT)));
            changed=true;folders++;
       }
     }
     if(changed)out=new ImmutableMethodImplementation(regs,ins,body.getTryBlocks(),body.getDebugItems());
   }
   if(out==null)return m;
   changes++;
   return new ImmutableMethod(owner,name,m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),out);
 }
 public static void main(String[] a)throws Exception {
    if(a.length==3){
      try(var in=new FileInputStream(a[2])){profile.load(in);}
      manager=profile.getProperty("manager","");
      draftClass=profile.getProperty("draft");
      helper=profile.getProperty("helper","");
      holder=profile.getProperty("holder","");
      inline="17".equals(profile.getProperty("major"));
    }
    try(var z=new ZipFile(a[0])){
      for(int i=1;i<=8;i++){
        String fn="classes"+(i==1?"":i)+".dex";
        var dex=new DexBackedDexFile(Opcodes.forApi(34),z.getInputStream(z.getEntry(fn)).readAllBytes());
        var rw=new DexRewriter(new RewriterModule(){
           public Rewriter<Method> getMethodRewriter(Rewriters r){return OppoPatch::change;}
        });
        var file=new File(a[1],"fix-"+fn);
        var pool=new DexPool(dex.getOpcodes());
        int n=changes;
        for(ClassDef c:dex.getClasses()){
          String type=c.getType();
          if(type.startsWith("Lcom/yozo/")||type.startsWith("Landes/oplus/documentsreader/")||
             type.equals(helper)||type.equals(draftClass)||type.equals(holder)||type.equals("Lemo/main/MainApp;")||
             type.equals(manager)||type.equals(profile.getProperty("convertUtil")))
             pool.internClass(ImmutableClassDef.of(rw.getClassDefRewriter().rewrite(c)));
          else pool.internClass(c);
        }
        if(changes==n)continue;
        try(var store=new Store(file)){pool.writeTo(store);}
        var built=DexFileFactory.loadDexFile(file,dex.getOpcodes());
        if(built.getClasses().size()!=dex.getClasses().size())throw new IOException(fn);
        System.out.println(fn+" changed "+(changes-n)+" methods / "+built.getClasses().size()+" classes");
      }
    }
    System.out.printf("save=%d tools=%d folders=%d paths=%d pdf=%d drafts=%d vault=%d%n",save,tools,folders,paths,pdf,drafts,removedVault);
    if(save!=1||tools!=(inline?3:2)||removedVault!=2||folders!=(inline?6:5)||paths!=(inline?23:profile.containsKey("convertUtil")?25:24)||pdf!=(inline?5:4)||drafts!=1)
       throw new AssertionError("Unexpected patch counts, manual review required");
 }
 static class Store extends org.jf.dexlib2.writer.io.FileDataStore implements AutoCloseable { Store(File f)throws IOException{super(f);} }
}
