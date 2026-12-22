package com.mhtmlunpacker.app;

public final class PreviewActivity$$ExternalSyntheticLambda9 implements Runnable {
    public final PreviewActivity f$0;
    public final byte[] f$1;
    public final String f$2;

    public PreviewActivity$$ExternalSyntheticLambda9(PreviewActivity previewActivity, byte[] bArr, String str) {
        this.f$0 = previewActivity;
        this.f$1 = bArr;
        this.f$2 = str;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$prepareAndShowImage$1(this.f$1, this.f$2);
    }
}
