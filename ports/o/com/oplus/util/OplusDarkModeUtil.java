package com.oplus.util;
public class OplusDarkModeUtil {public static boolean isNightMode(android.content.Context c){return (c.getResources().getConfiguration().uiMode & 48)==32;}}
