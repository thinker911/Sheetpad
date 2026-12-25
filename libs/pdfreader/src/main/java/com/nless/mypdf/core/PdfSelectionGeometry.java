package com.nless.mypdf.core;

import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 表格/多列版面的选择几何修正。
 *
 * <p>PDF 文本层（以及 OCR 兜底）给出的字符顺序通常是内容流顺序，而不是视觉阅读顺序。
 * 报价表这类“左列是两行高的单元格、右侧数量/单价/描述垂直居中”的版面，内容流可能是
 * 左列第一行 → 右侧各列 → 左列第二行；一维 start..end 选区会把右侧整段夹带进单元格换行
 * 中间。本类只依赖每个字形的归一化坐标（不区分 PDFBox 文字层还是 OCR 生成的字形），
 * 做三件事：</p>
 * <ol>
 *   <li>按起止字形确定纵向行带与锚点列，窄列选择时排除水平方向远离该列的其他列；</li>
 *   <li>跨列拖选时退化为矩形 x 包络，保留用户明确横向选中的右侧内容；</li>
 *   <li>结果按视觉行（从上到下、行内从左到右）排序，并可重建行/词分隔交给 Reflow。</li>
 * </ol>
 */
public final class PdfSelectionGeometry {

    /** 列间大沟约为 1.5 个字形高度（归一化坐标下 x/y 阈值数值近似通用）。 */
    private static final float COLUMN_GAP_EM = 1.5f;
    /** 同一视觉行的中心距约为 0.62 个行高。 */
    private static final float ROW_MATCH_EM = 0.62f;

    private PdfSelectionGeometry() {
    }

    /**
     * 返回几何修正后、按视觉顺序排列的选中字形索引。
     * 任何无法判定的情况都回退为原始连续区间，保证选择可用。
     */
    public static List<Integer> select(PdfTextPage page, int start, int end) {
        if (page == null || page.glyphs.isEmpty()) return Collections.emptyList();
        int n = page.glyphs.size();
        int lo = Math.max(0, Math.min(start, end));
        int hi = Math.min(n - 1, Math.max(start, end));
        if (hi < lo) return Collections.emptyList();

        // 全选保持原始顺序，避免改变整页复制/搜索的既有行为。
        if (lo == 0 && hi == n - 1) {
            return range(lo, hi);
        }

        try {
            float h = medianHeight(page);
            float colGap = COLUMN_GAP_EM * h;

            PdfTextPage.Glyph gs = page.glyphs.get(lo);
            PdfTextPage.Glyph ge = page.glyphs.get(hi);
            float sCy = cy(gs), eCy = cy(ge);
            float sCx = centerX(gs), eCx = centerX(ge);
            // v1.2.19：行带留白由 0.35h 收到 0.18h，避免选中态被吸到紧贴的上一/下一行。
            float yTop = Math.min(gs.normalizedBounds.top, ge.normalizedBounds.top) - 0.18f * h;
            float yBottom = Math.max(gs.normalizedBounds.bottom, ge.normalizedBounds.bottom) + 0.18f * h;

            // 纵向行带内的全部视觉行（含其他列），用于列段切分与同列扩张。
            List<List<Integer>> bandRows = clusterRows(page, yTop, yBottom, h);

            Seg startSeg = findColumnSegment(page, bandRows, sCx, sCy, h);
            Seg endSeg = findColumnSegment(page, bandRows, eCx, eCy, h);

            boolean crossColumn = isCrossColumn(startSeg, endSeg, colGap, h);

            float colL;
            float colR;
            if (crossColumn) {
                // 用户明确从一列拖到另一列：用两端 x 包络做矩形选择，不再做窄列裁剪。
                colL = Math.min(segLeft(startSeg, gs), segLeft(endSeg, ge));
                colR = Math.max(segRight(startSeg, gs), segRight(endSeg, ge));
            } else {
                // v1.2.19：不再用行带内其它行段把列边界扩张成「整行」——旧版一旦有左对齐
                // 或重叠的行段，colR 会被推到整行最右端，单元格换行后的后半截、甚至同行其他
                // 列都会被算进选区，复制出来的内容比手指划过的那段多。现在列边界只取两个
                // 锚点所在的列段；首行/末行再按手指落点截断。
                colL = Math.min(segLeft(startSeg, gs), segLeft(endSeg, ge));
                colR = Math.max(segRight(startSeg, gs), segRight(endSeg, ge));
            }

            float rowMatch = ROW_MATCH_EM * h;
            RectF startBounds = gs.normalizedBounds;
            RectF endBounds = ge.normalizedBounds;
            float edgeSlack = 0.15f * h;

            List<Integer> result = new ArrayList<>();
            for (int i = lo; i <= hi; i++) {
                RectF b = page.glyphs.get(i).normalizedBounds;
                if (b.bottom < yTop || b.top > yBottom) continue;
                // 与锚点列水平距离超过一个列沟的字形视为其他列（数量/单价/描述等）。
                boolean nearColumn = b.right >= colL - colGap * 0.6f
                        && b.left <= colR + colGap;
                if (!nearColumn) continue;
                // 首行按起点截断、末行按终点截断：只复制手指真正划过的那一段。
                float glyphCy = cy(page.glyphs.get(i));
                if (Math.abs(glyphCy - sCy) <= rowMatch && b.left < startBounds.left - edgeSlack) {
                    continue;
                }
                if (Math.abs(glyphCy - eCy) <= rowMatch && b.right > endBounds.right + edgeSlack) {
                    continue;
                }
                result.add(i);
            }

            if (result.isEmpty()) return range(lo, hi);
            sortByVisualRows(page, result, h);
            return result;
        } catch (RuntimeException error) {
            return range(lo, hi);
        }
    }

    /**
     * 把几何选中的字形重排成新的临时页：视觉行重新编号，行首/词间分隔按几何间隙生成，
     * 之后仍交给 {@link PdfTextReflow} 处理中文空格、软换行与段落边界。
     */
    public static PdfTextPage orderedPage(PdfTextPage page, List<Integer> ordered) {
        if (page == null || ordered == null || ordered.isEmpty()) {
            return new PdfTextPage(page == null ? 0 : page.pageIndex, new ArrayList<>());
        }
        float h = medianHeight(page);
        List<List<Integer>> rows = clusterGivenIndices(page, ordered, h);

        List<PdfTextPage.Glyph> glyphs = new ArrayList<>();
        int lineIndex = 0;
        for (List<Integer> row : rows) {
            Collections.sort(row, Comparator.comparingDouble(i ->
                    page.glyphs.get(i).normalizedBounds.left));
            PdfTextPage.Glyph previous = null;
            for (int j = 0; j < row.size(); j++) {
                PdfTextPage.Glyph origin = page.glyphs.get(row.get(j));
                String separator = "";
                if (j == 0) {
                    separator = "\n";
                } else if (previous != null) {
                    float gap = origin.normalizedBounds.left - previous.normalizedBounds.right;
                    boolean sourceWordGap = origin.separatorBefore != null
                            && origin.separatorBefore.contains(" ");
                    if (sourceWordGap || gap > 0.32f * h) {
                        separator = " ";
                    }
                }
                glyphs.add(new PdfTextPage.Glyph(
                        origin.text,
                        new RectF(origin.normalizedBounds),
                        separator,
                        lineIndex
                ));
                previous = origin;
            }
            lineIndex++;
        }
        return new PdfTextPage(page.pageIndex, glyphs);
    }

    // ---------------------------------------------------------------------
    // 几何聚类
    // ---------------------------------------------------------------------

    private static float medianHeight(PdfTextPage page) {
        List<Float> heights = new ArrayList<>();
        for (PdfTextPage.Glyph g : page.glyphs) {
            float h = g.normalizedBounds.height();
            if (h > 1e-5f) heights.add(h);
        }
        if (heights.isEmpty()) return 0.018f;
        Collections.sort(heights);
        return Math.max(heights.get(heights.size() / 2), 1e-3f);
    }

    private static float cy(PdfTextPage.Glyph g) {
        return (g.normalizedBounds.top + g.normalizedBounds.bottom) * 0.5f;
    }

    private static float centerX(PdfTextPage.Glyph g) {
        return (g.normalizedBounds.left + g.normalizedBounds.right) * 0.5f;
    }

    private static List<Integer> range(int lo, int hi) {
        List<Integer> list = new ArrayList<>(hi - lo + 1);
        for (int i = lo; i <= hi; i++) list.add(i);
        return list;
    }

    /** 收集与 [yTop,yBottom] 相交的字形并按视觉行聚类。 */
    private static List<List<Integer>> clusterRows(
            PdfTextPage page, float yTop, float yBottom, float h) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < page.glyphs.size(); i++) {
            RectF b = page.glyphs.get(i).normalizedBounds;
            if (b.bottom >= yTop && b.top <= yBottom) indices.add(i);
        }
        return clusterGivenIndices(page, indices, h);
    }

    private static List<List<Integer>> clusterGivenIndices(
            final PdfTextPage page, List<Integer> indices, final float h) {
        final float rowMatch = ROW_MATCH_EM * h;
        List<Integer> byY = new ArrayList<>(indices);
        Collections.sort(byY, Comparator.comparingDouble(i -> cy(page.glyphs.get(i))));

        List<List<Integer>> rows = new ArrayList<>();
        List<Float> centers = new ArrayList<>();
        for (Integer index : byY) {
            float c = cy(page.glyphs.get(index));
            int target = -1;
            for (int r = 0; r < centers.size(); r++) {
                if (Math.abs(c - centers.get(r)) <= rowMatch) {
                    target = r;
                    break;
                }
            }
            if (target < 0) {
                List<Integer> row = new ArrayList<>();
                row.add(index);
                rows.add(row);
                centers.add(c);
            } else {
                rows.get(target).add(index);
                float mean = centers.get(target);
                int count = rows.get(target).size();
                centers.set(target, mean + (c - mean) / count);
            }
        }
        for (List<Integer> row : rows) {
            Collections.sort(row, Comparator.comparingDouble(i ->
                    page.glyphs.get(i).normalizedBounds.left));
        }
        return rows;
    }

    private static final class Seg {
        final float l;
        final float r;

        Seg(float l, float r) {
            this.l = l;
            this.r = r;
        }
    }

    private static Seg rowUnion(PdfTextPage page, List<Integer> row) {
        if (row == null || row.isEmpty()) return null;
        float l = Float.MAX_VALUE;
        float r = -Float.MAX_VALUE;
        for (int i : row) {
            RectF b = page.glyphs.get(i).normalizedBounds;
            l = Math.min(l, b.left);
            r = Math.max(r, b.right);
        }
        return new Seg(l, r);
    }

    /** 找到锚点所在视觉行、且 x 包含锚点的列段；找不到时退化为锚点自身小列段。 */
    private static Seg findColumnSegment(
            PdfTextPage page, List<List<Integer>> rows, float anchorX, float anchorCy, float h) {
        float rowMatch = ROW_MATCH_EM * h;
        float colGap = COLUMN_GAP_EM * h;
        for (List<Integer> row : rows) {
            boolean nearY = false;
            for (int i : row) {
                if (Math.abs(cy(page.glyphs.get(i)) - anchorCy) <= rowMatch) {
                    nearY = true;
                    break;
                }
            }
            if (!nearY) continue;
            for (Seg seg : columnSegments(page, row, colGap)) {
                if (anchorX >= seg.l - h && anchorX <= seg.r + h) return seg;
            }
        }
        return new Seg(anchorX - h * 0.5f, anchorX + h * 0.5f);
    }

    private static List<Seg> columnSegments(PdfTextPage page, List<Integer> row, float colGap) {
        List<Seg> segs = new ArrayList<>();
        if (row == null || row.isEmpty()) return segs;
        List<Integer> sorted = new ArrayList<>(row);
        Collections.sort(sorted, Comparator.comparingDouble(i ->
                page.glyphs.get(i).normalizedBounds.left));
        float l = 0f;
        float r = 0f;
        boolean has = false;
        PdfTextPage.Glyph previous = null;
        for (int i : sorted) {
            RectF b = page.glyphs.get(i).normalizedBounds;
            if (!has) {
                l = b.left;
                r = b.right;
                has = true;
            } else if (b.left - previous.normalizedBounds.right > colGap) {
                segs.add(new Seg(l, r));
                l = b.left;
                r = b.right;
            } else {
                r = Math.max(r, b.right);
            }
            previous = page.glyphs.get(i);
        }
        if (has) segs.add(new Seg(l, r));
        return segs;
    }

    private static float segLeft(Seg seg, PdfTextPage.Glyph fallback) {
        return seg != null ? seg.l : fallback.normalizedBounds.left;
    }

    private static float segRight(Seg seg, PdfTextPage.Glyph fallback) {
        return seg != null ? seg.r : fallback.normalizedBounds.right;
    }

    private static boolean isCrossColumn(Seg a, Seg b, float colGap, float h) {
        if (a == null || b == null) return false;
        float gap = Math.max(a.l, b.l) - Math.min(a.r, b.r);
        float centerDistance = Math.abs((a.l + a.r) * 0.5f - (b.l + b.r) * 0.5f);
        return gap > colGap && centerDistance > 3.2f * h;
    }

    private static void sortByVisualRows(
            final PdfTextPage page, List<Integer> indices, final float h) {
        final float rowMatch = ROW_MATCH_EM * h;
        Collections.sort(indices, (ia, ib) -> {
            float ca = cy(page.glyphs.get(ia));
            float cb = cy(page.glyphs.get(ib));
            if (Math.abs(ca - cb) <= rowMatch) {
                return Float.compare(
                        page.glyphs.get(ia).normalizedBounds.left,
                        page.glyphs.get(ib).normalizedBounds.left);
            }
            return Float.compare(ca, cb);
        });
    }
}
