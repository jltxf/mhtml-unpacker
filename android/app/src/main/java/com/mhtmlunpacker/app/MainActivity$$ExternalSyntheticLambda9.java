package com.mhtmlunpacker.app;

import java.util.List;

public final class MainActivity$$ExternalSyntheticLambda9 implements Runnable {
    public final MainActivity f$0;
    public final List f$1;
    public final List f$2;
    public final List f$3;
    public final int f$4;
    public final boolean f$5;

    public MainActivity$$ExternalSyntheticLambda9(MainActivity mainActivity, List list, List list2, List list3, int i, boolean z) {
        this.f$0 = mainActivity;
        this.f$1 = list;
        this.f$2 = list2;
        this.f$3 = list3;
        this.f$4 = i;
        this.f$5 = z;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$startMarkdown$20(this.f$1, this.f$2, this.f$3, this.f$4, this.f$5);
    }
}
