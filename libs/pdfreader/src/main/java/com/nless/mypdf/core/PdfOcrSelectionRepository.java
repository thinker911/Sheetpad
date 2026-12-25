package com.nless.mypdf.core;

import android.content.Context;
import android.graphics.RectF;
import android.net.Uri;

import com.nless.pdf_search_engine.ocr.OcrPageRenderer;
import com.nless.pdf_search_engine.ocr.OcrPageResult;
import com.nless.pdf_search_engine.ocr.OcrRenderedPage;
import com.nless.pdf_search_engine.ocr.OcrTextBlock;
import com.nless.pdf_search_engine.paddle.PaddleOcrEngine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 扫描页 / 无文本层页面的按需 OCR 选词数据源。
 *
 * <p>复用 PDF 搜索模块已经打包的 PDFium 渲染与 Paddle Lite 识别能力，不额外引入 OCR 依赖。
 * 识别结果按文本行切分成与 {@link PdfTextSelectionRepository} 相同的 0..1 归一化字形模型，
 * 因此 {@code PdfOverlayView} 的选词高亮、拖柄、全选与复制流程对文字层和 OCR 页完全一致。</p>
 *
 * <p>仅在用户长按且该页没有可用文本层时识别当前页，不做整文档后台 OCR；结果按页少量缓存。
 * 所有渲染与识别固定在同一个后台线程串行执行。</p>
 */
public final class PdfOcrSelectionRepository {

    public interface Callback {
        void onLoaded(PdfTextPage page);
        void onError(Throwable error);
    }

    private static final int MAX_CACHED_PAGES = 6;

    /** 与搜索模块默认 OCR 渲染宽度保持一致，避免超大位图占用内存。 */
    private static final int RENDER_WIDTH_PX = 1280;

    private final Context appContext;
    private final Uri renderUri;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<Integer, PdfTextPage> cache = new LinkedHashMap<Integer, PdfTextPage>(
            MAX_CACHED_PAGES, 0.75f, true
    ) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, PdfTextPage> eldest) {
            return size() > MAX_CACHED_PAGES;
        }
    };

    private volatile boolean closed;
    private OcrPageRenderer pageRenderer;

    public PdfOcrSelectionRepository(Context context, Uri renderUri) {
        this.appContext = context == null ? null : context.getApplicationContext();
        this.renderUri = renderUri;
    }

    public void requestPage(final int pageIndex, final Callback callback) {
        if (callback == null) return;
        if (appContext == null || renderUri == null) {
            callback.onError(new IllegalStateException("OCR 数据源未就绪"));
            return;
        }

        synchronized (cache) {
            PdfTextPage cached = cache.get(pageIndex);
            if (cached != null) {
                callback.onLoaded(cached);
                return;
            }
        }

        executor.execute(() -> {
            if (closed) return;
            OcrRenderedPage rendered = null;
            try {
                if (pageRenderer == null) {
                    pageRenderer = new OcrPageRenderer();
                }
                rendered = pageRenderer.renderPage(
                        appContext, renderUri, pageIndex, RENDER_WIDTH_PX);
                if (rendered == null || rendered.bitmap == null) {
                    throw new IllegalStateException("页面渲染结果为空");
                }

                PaddleOcrEngine engine = PaddleOcrEngine.getInstance();
                // 与搜索共用进程级单例；initEngine 内部幂等，首次会加载本地模型。
                engine.initEngine(appContext);
                OcrPageResult result = engine.recognizePage(
                        appContext, rendered.bitmap, rendered.pageWidth, rendered.pageHeight);

                PdfTextPage page = convert(pageIndex, result, rendered);
                synchronized (cache) {
                    cache.put(pageIndex, page);
                }
                if (!closed) callback.onLoaded(page);
            } catch (Throwable error) {
                if (!closed) callback.onError(error);
            } finally {
                // recycle() 内部会回收渲染位图，不能再手动 bitmap.recycle()，避免双重回收。
                if (rendered != null) {
                    try {
                        rendered.recycle();
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
    }

    /**
     * 把 OCR 文本块转换成逐字形模型。
     *
     * <p>OCR 块通常是一整行，只给出整行矩形（部分模型带词框，但格式随模型变化），
     * 因此这里按该行的非空白字符数均分宽度。中文等宽场景命中足够准确；英文比例字体
     * 边界为近似值，用户仍可通过拖柄调整选区，复制文本以识别出的整行文字为准。</p>
     */
    private static PdfTextPage convert(int pageIndex, OcrPageResult result, OcrRenderedPage rendered) {
        List<PdfTextPage.Glyph> glyphs = new ArrayList<>();
        if (result == null || result.blocks == null) {
            return new PdfTextPage(pageIndex, glyphs);
        }

        float width = result.bitmapWidth > 0
                ? result.bitmapWidth
                : (rendered != null ? rendered.bitmapWidth : 0);
        float height = result.bitmapHeight > 0
                ? result.bitmapHeight
                : (rendered != null ? rendered.bitmapHeight : 0);
        if (width <= 0f) width = 1f;
        if (height <= 0f) height = 1f;

        int lineIndex = 0;
        for (OcrTextBlock block : result.blocks) {
            if (block == null || block.text == null || block.rectInBitmap == null) continue;

            String text = block.text;
            int codePointCount = text.codePointCount(0, text.length());
            if (codePointCount <= 0) continue;

            // 先统计非空白字符，空白不单独占高亮格，只作为词间分隔信息。
            int visibleCount = 0;
            for (int offset = 0; offset < text.length(); ) {
                int cp = text.codePointAt(offset);
                offset += Character.charCount(cp);
                if (!isWhitespace(cp)) visibleCount++;
            }
            if (visibleCount <= 0) continue;

            RectF rect = block.rectInBitmap;
            float left = clamp01(rect.left / width);
            float right = clamp01(rect.right / width);
            float top = clamp01(rect.top / height);
            float bottom = clamp01(rect.bottom / height);
            if (right <= left) right = clamp01(left + 0.002f);
            if (bottom <= top) bottom = clamp01(top + 0.002f);

            int visibleIndex = 0;
            boolean firstVisibleInLine = true;
            boolean pendingSpace = false;
            for (int offset = 0; offset < text.length(); ) {
                int cp = text.codePointAt(offset);
                int charCount = Character.charCount(cp);
                offset += charCount;

                if (isWhitespace(cp)) {
                    pendingSpace = true;
                    continue;
                }

                float charLeft = left + (right - left) * visibleIndex / visibleCount;
                float charRight = left + (right - left) * (visibleIndex + 1) / visibleCount;
                String separator = "";
                if (firstVisibleInLine) {
                    // 行首挂换行标记；第一行不需要分隔符。
                    if (!glyphs.isEmpty()) separator = "\n";
                    firstVisibleInLine = false;
                } else if (pendingSpace) {
                    separator = " ";
                }
                pendingSpace = false;

                glyphs.add(new PdfTextPage.Glyph(
                        new String(Character.toChars(cp)),
                        new RectF(charLeft, top, charRight, bottom),
                        separator,
                        lineIndex
                ));
                visibleIndex++;
            }
            lineIndex++;
        }

        return new PdfTextPage(pageIndex, glyphs);
    }

    private static boolean isWhitespace(int codePoint) {
        return codePoint == 0
                || Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint);
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0f;
        return Math.max(0f, Math.min(1f, value));
    }

    public void close() {
        if (closed) return;
        closed = true;
        synchronized (cache) {
            cache.clear();
        }
        executor.shutdown();
    }
}
