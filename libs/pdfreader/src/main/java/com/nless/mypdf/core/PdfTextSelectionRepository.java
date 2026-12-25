package com.nless.mypdf.core;

import android.content.Context;
import android.graphics.RectF;
import android.net.Uri;

import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor;
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDGraphicsState;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 使用 PdfBox-Android 按页解析文本层，并缓存少量最近页面。
 *
 * <p>所有 PDDocument 操作都固定在一个后台线程，避免 PDFBox 文档对象被并发访问。</p>
 */
public final class PdfTextSelectionRepository implements Closeable {

    public interface Callback {
        void onLoaded(PdfTextPage page);
        void onError(Throwable error);
    }

    private static final int MAX_CACHED_PAGES = 8;

    private final Context appContext;
    private final Uri pdfUri;
    private final String fallbackPath;
    private final String password;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<Integer, PdfTextPage> cache = new LinkedHashMap<Integer, PdfTextPage>(
            MAX_CACHED_PAGES,
            0.75f,
            true
    ) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, PdfTextPage> eldest) {
            return size() > MAX_CACHED_PAGES;
        }
    };

    private volatile boolean closed;
    private PDDocument document;

    public PdfTextSelectionRepository(Context context, Uri pdfUri, String fallbackPath) {
        this(context, pdfUri, fallbackPath, "");
    }

    public PdfTextSelectionRepository(Context context, Uri pdfUri, String fallbackPath, String password) {
        this.appContext = context.getApplicationContext();
        this.pdfUri = pdfUri;
        this.fallbackPath = fallbackPath;
        this.password = password == null ? "" : password;
    }

    public void requestPage(int pageIndex, Callback callback) {
        if (callback == null) return;

        synchronized (cache) {
            PdfTextPage cached = cache.get(pageIndex);
            if (cached != null) {
                callback.onLoaded(cached);
                return;
            }
        }

        executor.execute(() -> {
            if (closed) return;
            try {
                PDDocument doc = ensureDocument();
                if (pageIndex < 0 || pageIndex >= doc.getNumberOfPages()) {
                    throw new IOException("页码超出范围");
                }

                PdfTextPage page = extractPage(doc, pageIndex);
                synchronized (cache) {
                    cache.put(pageIndex, page);
                }
                if (!closed) callback.onLoaded(page);
            } catch (Throwable error) {
                if (!closed) callback.onError(error);
            }
        });
    }

    private PDDocument ensureDocument() throws IOException {
        if (document != null) return document;
        try (InputStream input = openInputStream()) {
            document = password.isEmpty() ? PDDocument.load(input) : PDDocument.load(input, password);
            return document;
        }
    }

    private InputStream openInputStream() throws IOException {
        InputStream input = null;
        if (pdfUri != null && "content".equalsIgnoreCase(pdfUri.getScheme())) {
            input = appContext.getContentResolver().openInputStream(pdfUri);
        } else if (pdfUri != null && pdfUri.getPath() != null) {
            File file = new File(pdfUri.getPath());
            if (file.isFile()) input = new FileInputStream(file);
        }

        if (input == null && fallbackPath != null && !fallbackPath.trim().isEmpty()) {
            File file = new File(fallbackPath);
            if (file.isFile()) input = new FileInputStream(file);
        }
        if (input == null) throw new IOException("无法读取源 PDF");
        return input;
    }

    public static PdfTextPage extractPage(PDDocument document, int pageIndex) throws IOException {
        PDPage page = document.getPage(pageIndex);
        PageTextStripper stripper = new PageTextStripper(pageIndex, page);
        stripper.setStartPage(pageIndex + 1);
        stripper.setEndPage(pageIndex + 1);
        stripper.setSortByPosition(true);
        stripper.setShouldSeparateByBeads(false);
        stripper.getText(document);
        return stripper.build();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        synchronized (cache) {
            cache.clear();
        }

        // PDDocument 的解析和关闭必须在同一后台线程串行执行，
        // 避免页面提取尚未结束时由 UI 线程并发 close。
        executor.execute(() -> {
            if (document != null) {
                try {
                    document.close();
                } catch (IOException ignored) {
                }
                document = null;
            }
        });
        executor.shutdown();
    }

    private static final class PageTextStripper extends PDFTextStripper {
        /** 与页面主文字方向的允许偏差；斜排的水印（常见 30°～60°）会因此被剔除。 */
        private static final float DIR_TOLERANCE_RAD = (float) Math.toRadians(5.0);
        /** 近乎白色的浅色字形视为水印/底纹，不进入可选中文本层。 */
        private static final float LIGHT_INK_MIN = 0.80f;
        private static final float LIGHT_INK_MAX_CHROMA = 0.08f;

        private final int pageIndex;
        private final float sourceWidth;
        private final float sourceHeight;
        private final List<RawGlyph> rawGlyphs = new ArrayList<>();
        private final Map<TextPosition, float[]> glyphColors = new java.util.IdentityHashMap<>();

        private String pendingSeparator = "";
        private int lineIndex = 0;

        /** 逐字形颜色/透明度必须在这里取：writeString 阶段图形状态已经跑到页尾了。 */
        @Override
        protected void processTextPosition(TextPosition text) {
            if (text != null) {
                try {
                    PDGraphicsState state = getGraphicsState();
                    if (state != null) {
                        // 水印常配 ca（非描边 alpha）< 0.5 的半透明填充；正文极少这样画。
                        float alpha = (float) state.getNonStrokeAlphaConstant();
                        float[] rgb = toRgb(state.getNonStrokingColor());
                        if (rgb != null || alpha < 0.999f) {
                            glyphColors.put(text, new float[]{
                                    rgb == null ? -1f : rgb[0],
                                    rgb == null ? -1f : rgb[1],
                                    rgb == null ? -1f : rgb[2],
                                    alpha
                            });
                        }
                    }
                } catch (RuntimeException ignored) {
                    // 颜色取不到就当未知，后面只按方向过滤。
                }
            }
            super.processTextPosition(text);
        }

        /** DeviceGray / DeviceRGB / DeviceCMYK 都折算成 0～1 的 RGB，取不到返回 null。 */
        private static float[] toRgb(PDColor color) {
            if (color == null || color.isPattern()) return null;
            float[] c = color.getComponents();
            if (c == null) return null;
            if (c.length == 1) return new float[]{c[0], c[0], c[0]};
            if (c.length == 3) return new float[]{c[0], c[1], c[2]};
            if (c.length == 4) {
                float k = c[3];
                return new float[]{
                        (1f - c[0]) * (1f - k),
                        (1f - c[1]) * (1f - k),
                        (1f - c[2]) * (1f - k)
                };
            }
            return null;
        }

        PageTextStripper(int pageIndex, PDPage page) throws IOException {
            this.pageIndex = pageIndex;
            PDRectangle cropBox = page.getCropBox();
            int rotation = normalizeRotation(page.getRotation());
            if (rotation == 90 || rotation == 270) {
                sourceWidth = Math.max(1f, cropBox.getHeight());
                sourceHeight = Math.max(1f, cropBox.getWidth());
            } else {
                sourceWidth = Math.max(1f, cropBox.getWidth());
                sourceHeight = Math.max(1f, cropBox.getHeight());
            }
        }

        @Override
        protected void writeWordSeparator() {
            if (!pendingSeparator.contains("\n")) pendingSeparator = " ";
        }

        @Override
        protected void writeLineSeparator() {
            pendingSeparator = "\n";
            lineIndex++;
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) {
            if (textPositions == null || textPositions.isEmpty()) return;

            boolean firstVisiblePosition = true;
            for (TextPosition position : textPositions) {
                if (position == null) continue;
                String unicode = position.getUnicode();
                if (unicode == null || unicode.isEmpty()) continue;

                if (isOnlyWhitespace(unicode)) {
                    if (!pendingSeparator.contains("\n")) pendingSeparator = " ";
                    continue;
                }

                float x = position.getX();
                float baselineY = position.getY();
                float width = Math.max(0.1f, position.getWidth());
                float height = Math.max(0.1f, position.getHeight());

                // TextPosition 的 y 是以页面左上角为原点的基线坐标。
                float left = clamp01(x / sourceWidth);
                float right = clamp01((x + width) / sourceWidth);
                float top = clamp01((baselineY - height) / sourceHeight);
                // 给下行部件留少量空间，视觉上更接近系统文本选择高亮。
                float bottom = clamp01((baselineY
                        + height * PdfTextGeometry.DESCENT_RATIO) / sourceHeight);

                if (right <= left) right = clamp01(left + 0.001f);
                if (bottom <= top) bottom = clamp01(top + 0.001f);

                String separator = firstVisiblePosition ? pendingSeparator : "";
                rawGlyphs.add(new RawGlyph(
                        unicode,
                        new RectF(left, top, right, bottom),
                        separator,
                        lineIndex,
                        position.getDir(),
                        glyphColors.get(position)
                ));
                firstVisiblePosition = false;
                pendingSeparator = "";
            }
        }

        /**
         * 过滤底纹/水印字形后产出文本页：
         * 1) 方向与页面主方向偏差超过 5° 的字形（斜排水印）丢弃；
         * 2) 半透明填充（ca &lt; 0.5）或接近纯白且无彩度的字形（浅色水印）丢弃。
         * 只有主方向占比不低于 30% 时才做方向过滤，避免整页旋转/竖排文档被误伤。
         */
        PdfTextPage build() {
            float dominantDir = dominantDirection();
            List<PdfTextPage.Glyph> glyphs = new ArrayList<>(rawGlyphs.size());
            boolean hasDominant = !Float.isNaN(dominantDir);
            for (RawGlyph raw : rawGlyphs) {
                if (hasDominant && !Float.isNaN(raw.dir)
                        && Math.abs(normalizeDir(raw.dir) - dominantDir) > DIR_TOLERANCE_RAD) {
                    continue;
                }
                if (isWatermarkInk(raw.ink)) continue;
                glyphs.add(new PdfTextPage.Glyph(raw.text, raw.bounds, raw.separator, raw.line));
            }
            return new PdfTextPage(pageIndex, glyphs);
        }

        private float dominantDirection() {
            if (rawGlyphs.isEmpty()) return Float.NaN;
            Map<Integer, Integer> buckets = new LinkedHashMap<>();
            int total = 0;
            for (RawGlyph raw : rawGlyphs) {
                if (Float.isNaN(raw.dir)) continue;
                total++;
                int bucket = Math.round(normalizeDir(raw.dir) / DIR_TOLERANCE_RAD);
                Integer count = buckets.get(bucket);
                buckets.put(bucket, count == null ? 1 : count + 1);
            }
            if (total == 0) return Float.NaN;
            int bestBucket = 0;
            int bestCount = -1;
            for (Map.Entry<Integer, Integer> entry : buckets.entrySet()) {
                if (entry.getValue() > bestCount) {
                    bestCount = entry.getValue();
                    bestBucket = entry.getKey();
                }
            }
            if (bestCount < total * 0.3f) return Float.NaN;
            return bestBucket * DIR_TOLERANCE_RAD;
        }

        private static float normalizeDir(float dir) {
            float d = dir;
            while (d >= (float) Math.PI / 2f) d -= (float) Math.PI;
            while (d < -(float) Math.PI / 2f) d += (float) Math.PI;
            return d;
        }

        /** ink = {r,g,b,alpha}，r 为 -1 表示颜色未知。 */
        private static boolean isWatermarkInk(float[] ink) {
            if (ink == null || ink.length < 4) return false;
            if (ink[3] < 0.5f) return true;
            if (ink[0] < 0f) return false;
            float min = Math.min(ink[0], Math.min(ink[1], ink[2]));
            float max = Math.max(ink[0], Math.max(ink[1], ink[2]));
            return min >= LIGHT_INK_MIN && (max - min) <= LIGHT_INK_MAX_CHROMA;
        }

        private static final class RawGlyph {
            final String text;
            final RectF bounds;
            final String separator;
            final int line;
            final float dir;
            final float[] ink;

            RawGlyph(String text, RectF bounds, String separator, int line, float dir, float[] ink) {
                this.text = text;
                this.bounds = bounds;
                this.separator = separator;
                this.line = line;
                this.dir = Float.isNaN(dir) ? Float.NaN : dir;
                this.ink = ink;
            }
        }

        private static boolean isOnlyWhitespace(String value) {
            for (int offset = 0; offset < value.length(); ) {
                int codePoint = value.codePointAt(offset);
                if (!Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint)) {
                    return false;
                }
                offset += Character.charCount(codePoint);
            }
            return true;
        }

        private static int normalizeRotation(int rotation) {
            int normalized = rotation % 360;
            return normalized < 0 ? normalized + 360 : normalized;
        }

        private static float clamp01(float value) {
            return Math.max(0f, Math.min(1f, value));
        }
    }
}
