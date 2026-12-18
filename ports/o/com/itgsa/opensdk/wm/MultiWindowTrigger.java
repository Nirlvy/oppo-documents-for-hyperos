package com.itgsa.opensdk.wm;
import android.app.Activity;
public class MultiWindowTrigger {
 public boolean isDeviceSupport(android.content.Context c){return false;}
 public void registerActivityMultiWindowAllowanceObserver(Activity a,ActivityMultiWindowAllowanceObserver o){}
 public void unregisterActivityMultiWindowAllowanceObserver(Activity a,ActivityMultiWindowAllowanceObserver o){}
 public boolean requestSwitchToSplitScreen(Activity a,SplitScreenParams p){return false;}
}
