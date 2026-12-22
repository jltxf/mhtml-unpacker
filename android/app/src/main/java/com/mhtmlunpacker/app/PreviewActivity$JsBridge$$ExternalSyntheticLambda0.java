package com.mhtmlunpacker.app;

public final class PreviewActivity$JsBridge$$ExternalSyntheticLambda0 implements Runnable {
    public final PreviewActivity.JsBridge f$0;
    public final String f$1;

    public PreviewActivity$JsBridge$$ExternalSyntheticLambda0(PreviewActivity.JsBridge jsBridge, String str) {
        this.f$0 = jsBridge;
        this.f$1 = str;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$onImageClick$0(this.f$1);
    }
}
