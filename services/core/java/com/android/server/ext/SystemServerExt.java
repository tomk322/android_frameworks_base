package com.android.server.ext;

import android.content.Context;
import android.os.Handler;

import com.android.internal.os.BackgroundThread;

/**
 * Minimal port of GrapheneOS's system_server extension entry point.
 *
 * @hide
 */
public final class SystemServerExt {

    public final Context context;
    public final Handler bgHandler;

    private SystemServerExt(Context systemContext) {
        context = systemContext;
        bgHandler = BackgroundThread.getHandler();
    }

    /*
     Called after system server has completed its initialization,
     but before any of the apps are started.

     Called from com.android.server.SystemServer#startOtherServices(), at the end of lambda
     that is passed into mActivityManagerService.systemReady()
     */
    public static void init(Context systemContext) {
        SystemServerExt sse = new SystemServerExt(systemContext);
        sse.bgHandler.post(sse::initBgThread);
    }

    void initBgThread() {
        BluetoothAutoOff.maybeInit(this);
    }
}
