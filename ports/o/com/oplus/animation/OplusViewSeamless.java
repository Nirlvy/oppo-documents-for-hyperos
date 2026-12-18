package com.oplus.animation;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;

/** A false result lets Documents launch the activity with the normal Android transition. */
public final class OplusViewSeamless {
    public static class AnimationCallback {}
    public static boolean setSeamlessView(View view, Context context, Bundle options, AnimationCallback callback) {
        return false;
    }
    public static boolean finishCurrentAnimation() { return false; }
    public static void setSkipViewSeamless(Activity activity) {}
}
