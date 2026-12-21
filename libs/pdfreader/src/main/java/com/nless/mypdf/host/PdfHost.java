package com.nless.mypdf.host;

import android.app.Activity;

/**
 * 阅读页把「打印」「分享」交回宿主 App 去做。
 *
 * 这一层是接入时新增的：上游 MyPDF 自己是完整 App，打印/分享写在它首页里；
 * 我们只把阅读页搬进来，没有它的文件库，所以这两件事由阅图注入实现，
 * 库存本身不依赖任何 App 侧代码，单独拿出来也能编。
 */
public final class PdfHost {

    public interface Actions {
        void onPrint(Activity activity, String path, String name);
        void onShare(Activity activity, String path, String name);
    }

    private static Actions actions;

    private PdfHost() {
    }

    public static void install(Actions impl) {
        actions = impl;
    }

    public static Actions get() {
        return actions;
    }
}
