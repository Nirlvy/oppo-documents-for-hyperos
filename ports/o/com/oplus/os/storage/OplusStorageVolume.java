package com.oplus.os.storage;
public class OplusStorageVolume {private android.os.storage.StorageVolume vol;public OplusStorageVolume(android.os.storage.StorageVolume v){vol=v;}public int getOplusReadOnlyType(){return android.os.Environment.MEDIA_MOUNTED_READ_ONLY.equals(vol.getState())?1:0;}}
