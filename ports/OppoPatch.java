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
 static int changes,paths,save,folders,tools,pdf;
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
   if(owner.equals("Lx9/g;")&&name.equals("u")){
      var b=new MutableMethodImplementation(body);
      if(regs!=8)throw new AssertionError();
      int i=lastCall(b,LIST,"add");
      b.addInstruction(i+1,new BuilderInstruction35c(INVOKE_STATIC,3,0,6,7,0,0,
         pdfRef("addConversions","V",LIST,"Ljava/io/File;","Landroid/view/View;")));
      int popup=lastCall(b,"Lcom/coui/appcompat/poplist/g;","s0");
      b.addInstruction(popup,new BuilderInstruction35c(INVOKE_STATIC,2,0,1,0,0,0,
         pdfRef("bindPopup","V",LIST,"Landroid/widget/PopupWindow;")));
      out=b;pdf++;
   }else if(owner.equals("Lx9/g;") && name.equals("p")){
      var b=new MutableMethodImplementation(body);
      if(regs!=7)throw new AssertionError();
      var orig=b.newLabelForIndex(0);
      // The unused AdapterView item-id parameter occupies v5/v6.
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,2,1,4,0,0,0,pdfRef("convert","Z",LIST,"I")));
      b.addInstruction(1,new BuilderInstruction11x(MOVE_RESULT,5));
      b.addInstruction(2,new BuilderInstruction21t(IF_EQZ,5,orig));
      b.addInstruction(3,new BuilderInstruction10x(RETURN_VOID));out=b;pdf++;
   }else if(owner.equals("Lcom/yozo/widget/option/QuickOptionAdapter;")&&name.equals("setItemData")&&m.getParameters().size()==2){
      var b=new MutableMethodImplementation(body);
      int i=lastCall(b,"Ljava/util/ArrayList;","addAll");
      b.addInstruction(i,new BuilderInstruction35c(INVOKE_STATIC,1,0,0,0,0,0,pdfRef("addEdit","V",LIST)));
      out=b;pdf++;
   }else if(owner.equals("Lcom/yozo/pdf/ViewControllerPdf$PdfReadQuickOption;")&&name.equals("onQuickOptionClicked")){
      var b=new MutableMethodImplementation(body);
      if(regs!=6)throw new AssertionError();
      var orig=b.newLabelForIndex(0);
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,1,5,0,0,0,0,pdfRef("edit","Z","Landroid/view/View;")));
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
   }else if(owner.equals("Lmm/a;") && name.equals("x") && m.getReturnType().equals(LIST)){
      var b=new MutableMethodImplementation(body);
      int i=b.getInstructions().size()-1;
      if(regs!=3 || b.getInstructions().get(i).getOpcode()!=RETURN_OBJECT)throw new AssertionError();
      b.addInstruction(i++,new BuilderInstruction35c(INVOKE_STATIC,2,0,2,0,0,0,ref("extend",LIST,LIST,OBJECT)));
      b.addInstruction(i,new BuilderInstruction11x(MOVE_RESULT_OBJECT,0));out=b;tools++;
   }else if(owner.endsWith("/impl/ui/AllToolsFragmentViewModel;") && name.equals("M")){
      var b=new MutableMethodImplementation(body);
      if(regs!=8 || m.getParameters().size()!=4) throw new AssertionError();
      var orig=b.newLabelForIndex(0);
      b.addInstruction(0,new BuilderInstruction35c(INVOKE_STATIC,2,4,7,0,0,0,ref("clicked","Z","Landroid/app/Activity;",OBJECT)));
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
     boolean draft=owner.equals("Lll/b;")&&name.equals("d")&&regs==10;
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
            ins.set(j,new ImmutableInstruction35c(INVOKE_STATIC,1,9,0,0,0,0,ref("draftBase",STRING,CTX)));
            changed=true;paths++;
       }else if(hasBrowser && op instanceof Instruction35c call && ri.getReference() instanceof MethodReference mr && mr.getName().equals("startActivity")&&call.getRegisterCount()==2){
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
    try(var z=new ZipFile(a[0])){
      for(int i=1;i<=7;i++){
        String fn="classes"+(i==1?"":i)+".dex";
        var dex=new DexBackedDexFile(Opcodes.forApi(34),z.getInputStream(z.getEntry(fn)).readAllBytes());
        var rw=new DexRewriter(new RewriterModule(){
           public Rewriter<Method> getMethodRewriter(Rewriters r){return OppoPatch::change;}
        });
        var file=new File(a[1],"fix-"+fn);
        var pool=new DexPool(dex.getOpcodes());
        int n=changes;
        for(ClassDef c:dex.getClasses()){
          if(c.getType().startsWith("Lcom/yozo/")||c.getType().startsWith("Landes/oplus/documentsreader/")|| Set.of("Lmm/a;","Lll/b;","Lmp/d;","Lemo/main/MainApp;","Lx9/g;").contains(c.getType()))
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
    System.out.printf("save=%d tools=%d folders=%d paths=%d%n",save,tools,folders,paths);
    if(save!=1||tools!=2||folders!=5||paths!=24||pdf!=4)throw new AssertionError();
 }
 static class Store extends org.jf.dexlib2.writer.io.FileDataStore implements AutoCloseable { Store(File f)throws IOException{super(f);} }
}
