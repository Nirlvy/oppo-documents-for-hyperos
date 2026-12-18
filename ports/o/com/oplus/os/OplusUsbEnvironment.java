package com.oplus.os;
import android.content.Context;
import android.os.Environment;
import android.os.storage.*;
import java.util.*;
public final class OplusUsbEnvironment {
 public static String getInternalPath(Context ctx){ return Environment.getExternalStorageDirectory().getAbsolutePath(); }
 public static String getExternalPath(Context ctx){
   for(StorageVolume v:ctx.getSystemService(StorageManager.class).getStorageVolumes())
     if(!v.isPrimary() && v.isRemovable() && v.getDirectory()!=null && Environment.MEDIA_MOUNTED.equals(v.getState()))return v.getDirectory().getAbsolutePath();
   return "";
 }
 public static String getMultiappSdDirectory(){return "/storage/emulated/999"; }
 public static List<String> getOtgPath(Context ctx){return new ArrayList<>();}
}
