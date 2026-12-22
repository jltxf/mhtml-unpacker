package com.mhtmlunpacker.app;

import java.io.File;

public final class MainActivity$$ExternalSyntheticLambda7 implements Runnable {
    public final MainActivity f$0;
    public final File f$1;
    public final int f$2;

    public MainActivity$$ExternalSyntheticLambda7(MainActivity mainActivity, File file, int i) {
        this.f$0 = mainActivity;
        this.f$1 = file;
        this.f$2 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$startUnpack$16(this.f$1, this.f$2);
    }
}
