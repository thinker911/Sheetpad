/*
 * 阅图 / Sheetpad —— DWG → CadBinary 原生直写
 *
 * 之前的链路：LibreDWG 把 DWG 翻成 DXF 文本（这张 20MB 施工图是 113MB 文本），写盘，
 * 再让 Kotlin 一行行读回来解析。三步都贵，手机上首次打开要十几秒。
 *
 * 这里改成：LibreDWG 在内存里解出图形 → 直接按 CadBinary 的二进制格式写盘，
 * 中间那份 113MB 文本彻底不存在。App 侧只是把这不到 10MB 的二进制读进内存。
 *
 * 格式必须和 libs/cadcore/.../io/CadBinary.kt 严格一致（大端、VERSION=1）：
 *   int magic('SPB1') int version int units str format str name
 *   int layerCount { str name int aci bool visible bool locked float lineWeight }
 *   int entityCount { byte type  str layer int color str handle(可空) ...payload }
 *   type: 1 LINE(start,end) 2 POINT(pos) 3 POLYLINE(closed,count,pts) 4 CIRCLE(center,r)
 *         5 ARC(center,r,a0,a1) 6 TEXT(pos,height,rotation,text)
 */

#ifdef __ANDROID__
#include <jni.h>
#include <android/log.h>
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#else
// 宿主机自测（scripts/test-cadbin.sh）：同一份代码不开 JNI，直接跑 convert()
#include <cstdio>
#define LOGI(...) (printf(__VA_ARGS__), printf("\n"))
#define LOGW(...) (fprintf(stderr, __VA_ARGS__), fprintf(stderr, "\n"))
#define LOGE(...) (fprintf(stderr, __VA_ARGS__), fprintf(stderr, "\n"))
#endif

#include <cmath>
#include <cstdio>
#include <cstring>
#include <string>
#include <unordered_map>
#include <vector>

extern "C" {
#include "dwg.h"
}
#include "dwg_api.h"

#if defined(__has_include)
#if __has_include("bits.h")
#include "bits.h"      /* Bit_Chain：写 DXF 时要自己搭一条输出链 */
#endif
#endif

#define LOG_TAG "cadbin"

namespace {

constexpr int32_t MAGIC = 0x53504231;  // "SPB1"
constexpr int32_t VERSION = 1;

constexpr int T_LINE = 1;
constexpr int T_POINT = 2;
constexpr int T_POLYLINE = 3;
constexpr int T_CIRCLE = 4;
constexpr int T_ARC = 5;
constexpr int T_TEXT = 6;

constexpr double PI = 3.14159265358979323846;
constexpr int MAX_DEPTH = 8;
constexpr int MAX_ENTITIES = 600000;

/** 大端写入，和 Java DataOutputStream 对齐 */
struct Buf {
    std::vector<unsigned char> d;

    void u8(int v) { d.push_back((unsigned char) (v & 0xFF)); }

    void i32(int32_t v) {
        auto u = (uint32_t) v;
        d.push_back((unsigned char) (u >> 24));
        d.push_back((unsigned char) (u >> 16));
        d.push_back((unsigned char) (u >> 8));
        d.push_back((unsigned char) u);
    }

    void f32(float v) {
        uint32_t u;
        memcpy(&u, &v, 4);
        d.push_back((unsigned char) (u >> 24));
        d.push_back((unsigned char) (u >> 16));
        d.push_back((unsigned char) (u >> 8));
        d.push_back((unsigned char) u);
    }

    void f64(double v) {
        uint64_t u;
        memcpy(&u, &v, 8);
        for (int i = 7; i >= 0; --i) d.push_back((unsigned char) (u >> (i * 8)));
    }

    void str(const char *s) {
        if (!s) {
            i32(-1);
            return;
        }
        size_t n = strlen(s);
        i32((int32_t) n);
        d.insert(d.end(), s, s + n);
    }

    void raw(const Buf &o) { d.insert(d.end(), o.d.begin(), o.d.end()); }

    size_t size() const { return d.size(); }
};

/** 2D 仿射：x' = a*x + b*y + e, y' = c*x + d*y + f */
struct Mat {
    double a = 1, b = 0, c = 0, d = 1, e = 0, f = 0;

    bool identity() const {
        return a == 1 && b == 0 && c == 0 && d == 1 && e == 0 && f == 0;
    }

    void map(double x, double y, double *ox, double *oy) const {
        *ox = a * x + b * y + e;
        *oy = c * x + d * y + f;
    }

    double scaleOf() const { return (std::fabs(a) + std::fabs(d)) * 0.5; }

    double rotationOf() const { return std::atan2(c, a); }

    /** this ∘ child */
    Mat then(const Mat &child) const {
        Mat r;
        r.a = a * child.a + b * child.c;
        r.b = a * child.b + b * child.d;
        r.e = a * child.e + b * child.f + e;
        r.c = c * child.a + d * child.c;
        r.d = c * child.b + d * child.d;
        r.f = c * child.e + d * child.f + f;
        return r;
    }
};

/** R2007+ 的字符串是 UTF-16，必须走 dynapi 的 utf8 转换，直接读 char* 是乱码 */
std::string utf8Field(void *entity, const char *entityName, const char *field) {
    char *p = nullptr;
    int isnew = 0;
    if (dwg_dynapi_entity_utf8text(entity, entityName, field, &p, &isnew, nullptr) && p) {
        std::string s(p);
        if (isnew) free(p);
        return s;
    }
    return std::string();
}

struct Ctx {
    Dwg_Data *dwg = nullptr;
    std::unordered_map<dwg_object *, std::string> layerNames;
    Buf ents;              // 图元区
    int count = 0;
    int unsupported = 0;
    bool truncated = false;
};

/** 句柄引用 → 对象 */
dwg_object *refObj(const BITCODE_H h) {
    if (!h) return nullptr;
    int err = 0;
    return dwg_ref_get_object(h, &err);
}

const char *layerNameOf(Ctx &ctx, dwg_object *entObj) {
    if (!entObj || !entObj->tio.entity) return "0";
    dwg_object *lo = refObj(entObj->tio.entity->layer);
    if (!lo) return "0";
    auto it = ctx.layerNames.find(lo);
    if (it != ctx.layerNames.end()) return it->second.c_str();
    Dwg_Object_LAYER *layer = dwg_object_to_LAYER(lo);
    std::string name = layer ? utf8Field(layer, "LAYER", "name") : std::string();
    if (name.empty()) name = "0";
    auto res = ctx.layerNames.emplace(lo, name);
    return res.first->second.c_str();
}

int colorOf(dwg_object *entObj) {
    if (!entObj || !entObj->tio.entity) return -1;
    int idx = entObj->tio.entity->color.index;
    // 256 = BYLAYER, 0 = BYBLOCK，交给上层按图层解析
    return (idx < 0 || idx == 256 || idx == 0) ? -1 : idx;
}

/** 写公共头：图层名 + 颜色 + 句柄（句柄一律 null，省空间，界面用不到） */
void head(Buf &b, const char *layer, int color) {
    b.str(layer);
    b.i32(color);
    b.str(nullptr);
}

void writePoint(Buf &b, double x, double y) {
    b.f64(x);
    b.f64(y);
}

/** bulge 圆弧化简成折线：bulge = tan(θ/4) */
void addBulge(std::vector<std::pair<double, double>> &pts,
              double x0, double y0, double x1, double y1, double bulge) {
    if (std::fabs(bulge) < 1e-9) return;
    double dx = x1 - x0, dy = y1 - y0;
    double chord = std::hypot(dx, dy);
    if (chord < 1e-12) return;
    double theta = 4.0 * std::atan(bulge);           // 圆心角（带符号）
    double r = chord / (2.0 * std::sin(std::fabs(theta) / 2.0));
    // 圆心：弦中点沿法线偏移
    double mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
    double h = std::sqrt(std::fmax(0.0, r * r - chord * chord / 4.0));
    double nx = -dy / chord, ny = dx / chord;
    double sign = (bulge > 0) ? 1.0 : -1.0;
    double cx = mx + nx * h * sign, cy = my + ny * h * sign;
    double a0 = std::atan2(y0 - cy, x0 - cx);
    int steps = (int) std::fmin(64.0, std::fmax(6.0, std::fabs(theta) / 0.12));
    for (int i = 1; i < steps; ++i) {
        double ang = a0 + theta * i / steps;
        pts.emplace_back(cx + r * std::cos(ang), cy + r * std::sin(ang));
    }
}

void emitPolyline(Ctx &ctx, const std::vector<std::pair<double, double>> &src,
                  bool closed, const Mat &m, const char *layer, int color) {
    if (src.size() < 2) return;
    std::vector<std::pair<double, double>> pts;
    pts.reserve(src.size() + 8);
    for (auto &p : src) {
        double x, y;
        m.map(p.first, p.second, &x, &y);
        pts.emplace_back(x, y);
    }

    Buf &b = ctx.ents;
    b.u8(T_POLYLINE);
    head(b, layer, color);
    b.u8(closed ? 1 : 0);
    b.i32((int32_t) pts.size());
    for (auto &p : pts) writePoint(b, p.first, p.second);
    ctx.count++;
}

/** 把 MTEXT 的格式码剥掉：\P 换行、\~ 空格，其余 \Xxx; 与花括号丢弃 */
std::string cleanMText(const char *raw) {
    std::string out;
    if (!raw) return out;
    for (const char *p = raw; *p; ++p) {
        char ch = *p;
        if (ch == '\\') {
            char n = *(p + 1);
            if (n == 'P') {
                out.push_back('\n');
                ++p;
                continue;
            }
            if (n == '~') {
                out.push_back(' ');
                ++p;
                continue;
            }
            // \fArial|b0;、\H1.5x;、\C1; 之类：跳到分号
            const char *q = p + 1;
            while (*q && *q != ';' && *q != '\\' && *q != '{' && *q != '}') ++q;
            if (*q == ';') {
                p = q;
                continue;
            }
            ++p;   // 未知转义，丢掉反斜杠和下一个字符
            continue;
        }
        if (ch == '{' || ch == '}') continue;
        out.push_back(ch);
    }
    // 去掉纯格式残留的空行尾巴
    while (!out.empty() && (out.back() == ' ' || out.back() == '\r')) out.pop_back();
    return out;
}

void emitText(Ctx &ctx, const char *text, double x, double y, double height,
              double rotationRad, const Mat &m, const char *layer, int color) {
    if (!text || !*text) return;
    std::string s(text);
    if (s.empty()) return;

    double px, py;
    m.map(x, y, &px, &py);
    double rot = rotationRad + m.rotationOf();
    double h = height * m.scaleOf();
    if (!(h > 0)) h = 2.5;

    // 多行（MTEXT 的 \P）拆成多条 TEXT，行距按 1.4 倍字高
    size_t pos = 0;
    int line = 0;
    while (pos <= s.size()) {
        size_t nl = s.find('\n', pos);
        std::string one = s.substr(pos, nl == std::string::npos ? std::string::npos : nl - pos);
        if (!one.empty()) {
            double lx = px, ly = py - line * h * 1.4;
            Buf &b = ctx.ents;
            b.u8(T_TEXT);
            head(b, layer, color);
            writePoint(b, lx, ly);
            b.f64(h);
            b.f64(rot);
            b.str(one.c_str());
            ctx.count++;
        }
        if (nl == std::string::npos) break;
        pos = nl + 1;
        line++;
    }
}

void walkEntities(Ctx &ctx, Dwg_Object_BLOCK_HEADER *bh, const Mat &m, int depth);

void emitInsert(Ctx &ctx, dwg_object *obj, const Mat &parent, int depth) {
    int err = 0;
    Dwg_Entity_INSERT *ins = dwg_object_to_INSERT(obj);
    if (!ins) return;

    dwg_object *bo = refObj(ins->block_header);
    if (!bo) return;
    Dwg_Object_BLOCK_HEADER *bh = dwg_object_to_BLOCK_HEADER(bo);
    if (!bh) return;

    double sx = ins->scale.x, sy = ins->scale.y;
    if (std::fabs(sx) < 1e-9) sx = 1;
    if (std::fabs(sy) < 1e-9) sy = 1;
    double rot = ins->rotation;
    double cs = std::cos(rot), sn = std::sin(rot);
    double bx = bh->base_pt.x, by = bh->base_pt.y;

    Mat local;
    local.a = cs * sx;
    local.b = -sn * sy;
    local.c = sn * sx;
    local.d = cs * sy;
    local.e = ins->ins_pt.x - (local.a * bx + local.b * by);
    local.f = ins->ins_pt.y - (local.c * bx + local.d * by);

    walkEntities(ctx, bh, parent.then(local), depth + 1);
}

void emitEntity(Ctx &ctx, dwg_object *obj, const Mat &m, int depth) {
    if (ctx.count >= MAX_ENTITIES) {
        ctx.truncated = true;
        return;
    }
    const char *layer = layerNameOf(ctx, obj);
    int color = colorOf(obj);

    switch (obj->fixedtype) {
        case DWG_TYPE_LINE: {
            Dwg_Entity_LINE *e = dwg_object_to_LINE(obj);
            if (!e) return;
            double x0, y0, x1, y1;
            m.map(e->start.x, e->start.y, &x0, &y0);
            m.map(e->end.x, e->end.y, &x1, &y1);
            Buf &b = ctx.ents;
            b.u8(T_LINE);
            head(b, layer, color);
            writePoint(b, x0, y0);
            writePoint(b, x1, y1);
            ctx.count++;
            return;
        }
        case DWG_TYPE_POINT: {
            Dwg_Entity_POINT *e = dwg_object_to_POINT(obj);
            if (!e) return;
            double x, y;
            m.map(e->x, e->y, &x, &y);
            Buf &b = ctx.ents;
            b.u8(T_POINT);
            head(b, layer, color);
            writePoint(b, x, y);
            ctx.count++;
            return;
        }
        case DWG_TYPE_CIRCLE: {
            Dwg_Entity_CIRCLE *e = dwg_object_to_CIRCLE(obj);
            if (!e) return;
            double x, y;
            m.map(e->center.x, e->center.y, &x, &y);
            Buf &b = ctx.ents;
            b.u8(T_CIRCLE);
            head(b, layer, color);
            writePoint(b, x, y);
            b.f64(e->radius * m.scaleOf());
            ctx.count++;
            return;
        }
        case DWG_TYPE_ARC: {
            Dwg_Entity_ARC *e = dwg_object_to_ARC(obj);
            if (!e) return;
            double x, y;
            m.map(e->center.x, e->center.y, &x, &y);
            Buf &b = ctx.ents;
            b.u8(T_ARC);
            head(b, layer, color);
            writePoint(b, x, y);
            b.f64(e->radius * m.scaleOf());
            b.f64(e->start_angle * PI / 180.0 + m.rotationOf());
            b.f64(e->end_angle * PI / 180.0 + m.rotationOf());
            ctx.count++;
            return;
        }
        case DWG_TYPE_LWPOLYLINE: {
            Dwg_Entity_LWPOLYLINE *e = dwg_object_to_LWPOLYLINE(obj);
            if (!e || !e->points || e->num_points < 2) return;
            // 先按原坐标铺（含 bulge），再套矩阵，避免 bulge 在变换后失真
            std::vector<std::pair<double, double>> pts;
            pts.reserve(e->num_points + 16);
            for (BITCODE_BL i = 0; i < e->num_points; ++i) {
                double x = e->points[i].x, y = e->points[i].y;
                pts.emplace_back(x, y);
                bool hasBulge = e->bulges && i < e->num_bulges && std::fabs(e->bulges[i]) > 1e-9;
                if (hasBulge && i + 1 < e->num_points) {
                    addBulge(pts, x, y, e->points[i + 1].x, e->points[i + 1].y, e->bulges[i]);
                }
            }
            bool closed = (e->flag & 512) != 0 || (e->flag & 1) != 0;
            emitPolyline(ctx, pts, closed, m, layer, color);
            return;
        }
        case DWG_TYPE_POLYLINE_2D: {
            Dwg_Entity_POLYLINE_2D *e = dwg_object_to_POLYLINE_2D(obj);
            if (!e || !e->vertex || e->num_owned < 2) return;
            std::vector<std::pair<double, double>> pts;
            pts.reserve(e->num_owned + 16);
            double prevX = 0, prevY = 0;
            bool hasPrev = false;
            for (BITCODE_BL i = 0; i < e->num_owned; ++i) {
                dwg_object *vo = refObj(e->vertex[i]);
                if (!vo) continue;
                Dwg_Entity_VERTEX_2D *v = dwg_object_to_VERTEX_2D(vo);
                if (!v) continue;
                double x = v->point.x, y = v->point.y;
                pts.emplace_back(x, y);
                if (hasPrev && std::fabs(v->bulge) > 1e-9) {
                    addBulge(pts, prevX, prevY, x, y, v->bulge);
                }
                prevX = x;
                prevY = y;
                hasPrev = true;
            }
            bool closed = (e->flag & 1) != 0;
            emitPolyline(ctx, pts, closed, m, layer, color);
            return;
        }
        case DWG_TYPE_TEXT: {
            Dwg_Entity_TEXT *e = dwg_object_to_TEXT(obj);
            if (!e) return;
            {
                std::string tv = utf8Field(e, "TEXT", "text_value");
                emitText(ctx, tv.c_str(), e->ins_pt.x, e->ins_pt.y, e->height, e->rotation,
                         m, layer, color);
            }
            return;
        }
        case DWG_TYPE_ATTDEF: {
            Dwg_Entity_ATTDEF *e = dwg_object_to_ATTDEF(obj);
            if (!e) return;
            std::string t = utf8Field(e, "ATTDEF", "default_value");
            if (t.empty()) t = utf8Field(e, "ATTDEF", "tag");
            emitText(ctx, t.c_str(), e->ins_pt.x, e->ins_pt.y, e->height, e->rotation, m, layer, color);
            return;
        }
        case DWG_TYPE_ATTRIB: {
            Dwg_Entity_ATTRIB *e = dwg_object_to_ATTRIB(obj);
            if (!e) return;
            {
                std::string tv = utf8Field(e, "TEXT", "text_value");
                emitText(ctx, tv.c_str(), e->ins_pt.x, e->ins_pt.y, e->height, e->rotation,
                         m, layer, color);
            }
            return;
        }
        case DWG_TYPE_MTEXT: {
            Dwg_Entity_MTEXT *e = dwg_object_to_MTEXT(obj);
            if (!e) return;
            std::string s = cleanMText(utf8Field(e, "MTEXT", "text").c_str());
            double rot = std::atan2(e->x_axis_dir.y, e->x_axis_dir.x);
            if (!(std::fabs(e->x_axis_dir.x) + std::fabs(e->x_axis_dir.y) > 1e-9)) rot = 0;
            double h = e->text_height > 0 ? e->text_height : 2.5;
            emitText(ctx, s.c_str(), e->ins_pt.x, e->ins_pt.y, h, rot, m, layer, color);
            return;
        }
        case DWG_TYPE_INSERT: {
            if (depth < MAX_DEPTH) emitInsert(ctx, obj, m, depth);
            else ctx.unsupported++;
            return;
        }
        case DWG_TYPE_MINSERT: {
            // MINSERT 是阵列块参照；当前转换器尚未展开行列阵列，不能当作普通 INSERT。
            ctx.unsupported++;
            return;
        }
        case DWG_TYPE_SPLINE: {
            // 样条先用控制点连成折线：画出来是近似形状，比整段缺失好
            Dwg_Entity_SPLINE *e = dwg_object_to_SPLINE(obj);
            if (!e || !e->ctrl_pts || e->num_ctrl_pts < 2) return;
            std::vector<std::pair<double, double>> pts;
            pts.reserve(e->num_ctrl_pts);
            for (BITCODE_BL i = 0; i < e->num_ctrl_pts; ++i) {
                pts.emplace_back(e->ctrl_pts[i].x, e->ctrl_pts[i].y);
            }
            emitPolyline(ctx, pts, e->closed_b, m, layer, color);
            return;
        }
        default:
            // 不支持的图元必须让整条原生快路径失败并回退 DXF，不能静默丢图元。
            ctx.unsupported++;
            return;
    }
}

void walkEntities(Ctx &ctx, Dwg_Object_BLOCK_HEADER *bh, const Mat &m, int depth) {
    if (!bh || depth > MAX_DEPTH || !bh->entities) return;
    for (BITCODE_BL i = 0; i < bh->num_owned; ++i) {
        dwg_object *eo = refObj(bh->entities[i]);
        if (!eo) continue;
        if (eo->supertype != DWG_SUPERTYPE_ENTITY) continue;
        if (!eo->tio.entity) continue;
        if (eo->tio.entity->invisible) continue;   // 不可见图元不画
        emitEntity(ctx, eo, m, depth);
        if (ctx.count >= MAX_ENTITIES) {
            ctx.truncated = true;
            return;
        }
    }
}

/**
 * 顶层实体 = 模型空间 + 各图纸空间里的实体。
 *
 * 不靠名字判断（R2018 的块名走的是 UTF-16 编码，字符串读出来是乱码）：
 * 模型空间取 BLOCK_CONTROL.model_space，图纸空间取每个 LAYOUT 的 block_header。
 * 两条路都没拿到时退化成"没有任何 INSERT 引用的块头"。
 */
void collectTopLevel(Ctx &ctx) {
    Dwg_Data *dwg = ctx.dwg;
    std::vector<dwg_object *> spaces;

    auto pushSpace = [&](dwg_object *o) {
        if (!o) return;
        for (auto *s : spaces) if (s == o) return;
        spaces.push_back(o);
    };

    for (BITCODE_BL i = 0; i < dwg->num_objects; ++i) {
        dwg_object *o = dwg_get_object(dwg, i);
        if (!o) continue;
        if (o->fixedtype == DWG_TYPE_BLOCK_CONTROL) {
            Dwg_Object_BLOCK_CONTROL *bc = dwg_object_to_BLOCK_CONTROL(o);
            if (bc) {
                pushSpace(refObj(bc->model_space));
                pushSpace(refObj(bc->paper_space));
            }
        } else if (o->fixedtype == DWG_TYPE_LAYOUT) {
            Dwg_Object_LAYOUT *lo = dwg_object_to_LAYOUT(o);
            if (lo) pushSpace(refObj(lo->block_header));
        }
    }

    if (spaces.empty()) {
        LOGE("no space block header found, fallback to owner scan");
        return;
    }

    Mat ident;
    LOGI("spaces=%zu", spaces.size());
    for (auto *so : spaces) {
        if (so->fixedtype != DWG_TYPE_BLOCK_HEADER) continue;
        Dwg_Object_BLOCK_HEADER *bh = dwg_object_to_BLOCK_HEADER(so);
        if (!bh) continue;
        walkEntities(ctx, bh, ident, 0);
        if (ctx.count >= MAX_ENTITIES) break;
    }
}

void writeLayers(Buf &b, Dwg_Data *dwg) {
    std::vector<dwg_object *> layers;
    for (BITCODE_BL i = 0; i < dwg->num_objects; ++i) {
        dwg_object *o = dwg_get_object(dwg, i);
        if (!o || o->fixedtype != DWG_TYPE_LAYER) continue;
        layers.push_back(o);
    }
    if (layers.empty()) {
        b.i32(1);
        b.str("0");
        b.i32(7);
        b.u8(1);
        b.u8(0);
        b.f32(0.25f);
        return;
    }
    b.i32((int32_t) layers.size());
    for (auto *o : layers) {
        Dwg_Object_LAYER *l = dwg_object_to_LAYER(o);
        std::string nm = l ? utf8Field(l, "LAYER", "name") : std::string();
        b.str(nm.empty() ? "0" : nm.c_str());
        b.i32(l ? l->color.index : 7);
        // 0.15 图层没有 on 字段，改为 !off（off=1 表示关闭）
        b.u8(l && !l->off ? 1 : 0);
        b.u8(l && l->locked ? 1 : 0);
        b.f32(0.25f);
    }
}

/** 单位：$INSUNITS，读不到按毫米（4） */
int unitsOf(Dwg_Data *dwg) {
    int u = (int) dwg->header_vars.INSUNITS;
    if (u < 0 || u > 20) u = 4;
    return u;
}

int convert(const char *dwgPath, const char *binPath) {
    Dwg_Data dwg;
    memset(&dwg, 0, sizeof(dwg));
    int err = dwg_read_file(dwgPath, &dwg);
    if (err >= DWG_ERR_CRITICAL) {
        LOGE("dwg_read_file failed: %d", err);
        dwg_free(&dwg);
        return 100 + err;
    }

    Ctx ctx;
    ctx.dwg = &dwg;
    collectTopLevel(ctx);
    LOGI("entities=%d unsupported=%d truncated=%d", ctx.count, ctx.unsupported,
         ctx.truncated ? 1 : 0);

    // 原生格式尚未覆盖全部 DXF/CAD 元数据和图元类型。任何不完整迹象都必须失败，
    // 由 Kotlin 调用方回退到完整 DWG→DXF→DxfReader 路径。
    if (ctx.truncated) {
        dwg_free(&dwg);
        return 204;
    }
    if (ctx.unsupported > 0) {
        dwg_free(&dwg);
        return 203;
    }
    if (ctx.count == 0) {
        dwg_free(&dwg);
        return 200;   // 一个图元都没解出来，交给 Kotlin 回退到 DXF 通道
    }

    Buf headBuf;
    headBuf.i32(MAGIC);
    headBuf.i32(VERSION);
    headBuf.i32(unitsOf(&dwg));
    headBuf.str("DWG");
    headBuf.str(nullptr);      // sourceName 由 Kotlin 侧补
    writeLayers(headBuf, &dwg);
    headBuf.i32(ctx.count);
    headBuf.raw(ctx.ents);

    FILE *out = fopen(binPath, "wb");
    if (!out) {
        dwg_free(&dwg);
        return 101;
    }
    size_t wrote = fwrite(headBuf.d.data(), 1, headBuf.size(), out);
    fclose(out);
    dwg_free(&dwg);

    if (wrote != headBuf.size()) return 102;
    LOGI("wrote %zu bytes", wrote);
    return 0;
}

/**
 * DWG → DXF（给"导出 DXF"和原生通道失败时的回退用）。
 * 做法和官方的 dwg2dxf 一样：读进内存，再让 out_dxf 把它写成文本。
 */
extern "C" int dwg_write_dxf(Bit_Chain *restrict dat, Dwg_Data *restrict dwg);

int toDxf(const char *dwgPath, const char *dxfPath) {
    Dwg_Data dwg;
    memset(&dwg, 0, sizeof(dwg));
    int err = dwg_read_file(dwgPath, &dwg);
    if (err >= DWG_ERR_CRITICAL) {
        dwg_free(&dwg);
        return 100 + err;
    }
    Bit_Chain dat;
    memset(&dat, 0, sizeof(dat));
    dat.version = dwg.header.version;
    dat.from_version = dwg.header.from_version;
    dat.fh = fopen(dxfPath, "wb");
    if (!dat.fh) {
        dwg_free(&dwg);
        return 101;
    }
    int werr = dwg_write_dxf(&dat, &dwg);
    fclose(dat.fh);
    dwg_free(&dwg);
    // werr 是位掩码：INVALIDTYPE/SECTIONNOTFOUND/NOTYETSUPPORTED 这些非致命位
    // （实测天正大图返回 1444）文本其实已经写出来了，不能当失败抛给上层。
    if (werr >= DWG_ERR_CRITICAL) {
        LOGW("dwg_write_dxf critical: %d", werr);
        return werr;
    }
    if (werr) LOGW("dwg_write_dxf non-critical: %d (继续使用)", werr);
    return 0;
}

#ifdef __ANDROID__
std::string jstr(JNIEnv *env, jstring s) {
    if (!s) return std::string();
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string out(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}
#endif

}  // namespace

#ifdef CADBIN_HOST_TEST
int main(int argc, char **argv) {
    if (argc < 3) {
        fprintf(stderr, "usage: cadbin_test <in.dwg> <out.bin>\n");
        return 2;
    }
    int r = convert(argv[1], argv[2]);
    printf("convert=%d\n", r);
    if (argc > 3) {
        int d = toDxf(argv[1], argv[3]);
        printf("toDxf=%d\n", d);
    }
    return r == 0 ? 0 : 1;
}
#endif

#ifdef __ANDROID__
extern "C" JNIEXPORT jint JNICALL
Java_com_hongqi_cadtouch_io_CadBinBridge_nativeDwgToCadBinary(JNIEnv *env, jclass,
                                                             jstring dwgPath, jstring binPath) {
    std::string in = jstr(env, dwgPath);
    std::string out = jstr(env, binPath);
    if (in.empty() || out.empty()) return -1;
    return convert(in.c_str(), out.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_hongqi_cadtouch_io_DwgBridge_dwgToDxf(JNIEnv *env, jclass, jstring a, jstring b) {
    std::string in = jstr(env, a);
    std::string out = jstr(env, b);
    if (in.empty() || out.empty()) return -1;
    return toDxf(in.c_str(), out.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_hongqi_cadtouch_io_DwgBridge_dxfToDwg(JNIEnv *env, jclass, jstring, jstring) {
    return -2;   // LibreDWG 0.13 的 DXF 读入不完整，这条方向一直不支持
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_hongqi_cadtouch_io_DwgBridge_libVersion(JNIEnv *env, jclass) {
    char buf[64];
    snprintf(buf, sizeof(buf), "%d.%d", LIBREDWG_VERSION_MAJOR, LIBREDWG_VERSION_MINOR);
    return env->NewStringUTF(buf);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_hongqi_cadtouch_io_CadBinBridge_nativeVersion(JNIEnv *env, jclass) {
    char buf[64];
    snprintf(buf, sizeof(buf), "LibreDWG %d.%d (native binary)", LIBREDWG_VERSION_MAJOR, LIBREDWG_VERSION_MINOR);
    return env->NewStringUTF(buf);
}
#endif
