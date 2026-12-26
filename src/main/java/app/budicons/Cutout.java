package app.budicons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Finds the earbud pictures in a screenshot of the phone's Device details screen and cuts them out.
 * There, each picture lies on a disc of one flat colour. Works on plain ARGB pixels.
 */
final class Cutout {
    /** Screenshots are exact, but a messaging app may have recompressed one a little. */
    private static final int SAME = 2;

    private Cutout() {}

    /** A picture as ARGB pixels, row by row. */
    static final class Pic {
        final int w;
        final int h;
        final int[] px;

        Pic(int w, int h, int[] px) {
            this.w = w;
            this.h = h;
            this.px = px;
        }
    }

    private static final class Disc {
        int color;
        int cx;
        int cy;
        int r;
    }

    /** The pictures from left to right, or an empty list when this is not such a screenshot. */
    static List<Pic> parts(Pic shot) {
        List<Pic> parts = new ArrayList<>();
        for (Disc disc : discs(shot)) {
            Pic part = cut(shot, disc);
            if (part != null) {
                parts.add(part);
            }
        }
        return parts;
    }

    /**
     * For a page that is open right now and may still be loading: the pictures of its topmost row
     * that has photos. Empty while a disc there has no picture yet, where parts() would go on with
     * the others. Buttons with a one-colour symbol are passed over.
     */
    static List<Pic> complete(Pic shot) {
        for (List<Disc> row : rows(allDiscs(shot))) {
            List<Pic> parts = new ArrayList<>();
            boolean symbols = false;
            for (Disc disc : row) {
                Pic part = cut(shot, disc);
                if (part == null) {
                    return new ArrayList<>();
                }
                symbols |= isSymbol(part);
                parts.add(part);
            }
            if (!symbols) {
                return parts;
            }
        }
        return new ArrayList<>();
    }

    /** Mostly one flat colour, as a button's symbol is and a photo is not. */
    static boolean isSymbol(Pic part) {
        int[] counts = new int[1 << 18];
        int solid = 0;
        int most = 0;
        for (int p : part.px) {
            if (p >>> 24 == 255) {
                solid++;
                int key = p >> 6 & 0x3F000 | p >> 4 & 0xFC0 | p >> 2 & 0x3F;
                most = Math.max(most, ++counts[key]);
            }
        }
        return most > solid * 0.6f;
    }

    /** True when two cut-outs show the same, give or take what a repainted screen changes. */
    static boolean alike(Pic a, Pic b) {
        if (a.w != b.w || a.h != b.h) {
            return false;
        }
        long far = 0;
        for (int i = 0; i < a.px.length; i++) {
            int p = a.px[i];
            int q = b.px[i];
            for (int shift = 0; shift < 32; shift += 8) {
                far += Math.abs((p >>> shift & 255) - (q >>> shift & 255));
            }
        }
        return far <= a.px.length * 4L;
    }

    /** One picture for the tile: the left and right buds side by side, without the case. */
    static Pic pair(List<Pic> parts) {
        return parts.size() == 1 ? parts.get(0)
                : beside(parts.get(0), parts.get(parts.size() - 1));
    }

    /**
     * The left and the right bud from one picture that shows both next to each other, or null when
     * there is no clear gap between them.
     */
    static List<Pic> split(Pic both) {
        Pic p = trim(both);
        if (p == null) {
            return null;
        }
        int from = 0;
        int most = 0;
        int run = 0;
        for (int x = p.w / 3; x < p.w * 2 / 3; x++) {
            boolean empty = true;
            for (int y = 0; y < p.h && empty; y++) {
                empty = p.px[y * p.w + x] >>> 24 <= 32;
            }
            run = empty ? run + 1 : 0;
            if (run > most) {
                most = run;
                from = x - run + 1;
            }
        }
        if (most == 0) {
            return null;
        }
        Pic left = trim(part(p, 0, from));
        Pic right = trim(part(p, from + most, p.w));
        return left == null || right == null || Math.min(left.h, right.h) * 10
                < Math.max(left.h, right.h) * 7 ? null : List.of(left, right);
    }

    private static Pic part(Pic p, int from, int to) {
        int[] out = new int[(to - from) * p.h];
        for (int y = 0; y < p.h; y++) {
            System.arraycopy(p.px, y * p.w + from, out, y * (to - from), to - from);
        }
        return new Pic(to - from, p.h, out);
    }

    private static boolean same(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) <= SAME
                && Math.abs((a >> 8 & 255) - (b >> 8 & 255)) <= SAME
                && Math.abs((a & 255) - (b & 255)) <= SAME;
    }

    /** Flat round areas of a fitting size that stand in one row. */
    private static List<Disc> discs(Pic s) {
        return bestRow(allDiscs(s));
    }

    private static List<Disc> allDiscs(Pic s) {
        List<Disc> found = new ArrayList<>();
        boolean[] seen = new boolean[s.px.length];
        int[] stack = new int[s.px.length];
        int small = s.w * 9 / 100;
        int large = s.w * 35 / 100;
        for (int start = 0; start < s.px.length; start++) {
            if (seen[start]) {
                continue;
            }
            int color = s.px[start];
            int size = 0;
            int left = s.w;
            int right = -1;
            int top = s.h;
            int bottom = -1;
            int depth = 0;
            stack[depth++] = start;
            seen[start] = true;
            while (depth > 0) {
                int i = stack[--depth];
                int x = i % s.w;
                int y = i / s.w;
                size++;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
                if (x > 0) {
                    depth = visit(s, seen, stack, depth, i - 1, color);
                }
                if (x < s.w - 1) {
                    depth = visit(s, seen, stack, depth, i + 1, color);
                }
                if (y > 0) {
                    depth = visit(s, seen, stack, depth, i - s.w, color);
                }
                if (y < s.h - 1) {
                    depth = visit(s, seen, stack, depth, i + s.w, color);
                }
            }
            int w = right - left + 1;
            int h = bottom - top + 1;
            // The battery badge bites a little off the top. The picture takes up part of the middle.
            if (w < small || w > large || h > w * 1.04f || h < w * 0.8f
                    || size < w * w * 0.3f || size > w * w * 0.8f) {
                continue;
            }
            Disc disc = new Disc();
            disc.color = color;
            disc.r = w / 2;
            disc.cx = left + disc.r;
            disc.cy = bottom - disc.r;
            if (isRound(s, disc)) {
                found.add(disc);
            }
        }
        return found;
    }

    private static int visit(Pic s, boolean[] seen, int[] stack, int depth, int i, int color) {
        if (!seen[i] && same(s.px[i], color)) {
            seen[i] = true;
            stack[depth++] = i;
        }
        return depth;
    }

    /** Disc colour just inside the rim, another colour just outside it, all along the lower half. */
    private static boolean isRound(Pic s, Disc d) {
        int good = 0;
        int tried = 0;
        for (int degrees = 0; degrees <= 180; degrees += 10) {
            double a = Math.toRadians(degrees);
            int in = at(s, d.cx + Math.cos(a) * d.r * 0.95, d.cy + Math.sin(a) * d.r * 0.95);
            int out = at(s, d.cx + Math.cos(a) * d.r * 1.04, d.cy + Math.sin(a) * d.r * 1.04);
            tried++;
            if (in != 0 && same(in, d.color) && (out == 0 || !same(out, d.color))) {
                good++;
            }
        }
        return good >= tried - 1;
    }

    private static int at(Pic s, double x, double y) {
        int xi = (int) Math.round(x);
        int yi = (int) Math.round(y);
        return xi < 0 || yi < 0 || xi >= s.w || yi >= s.h ? 0 : s.px[yi * s.w + xi];
    }

    /** The two or three discs of one size and height, sorted from left to right. */
    private static List<Disc> bestRow(List<Disc> all) {
        List<Disc> best = new ArrayList<>();
        for (Disc first : all) {
            List<Disc> row = new ArrayList<>();
            for (Disc other : all) {
                if (inRow(first, other)) {
                    row.add(other);
                }
            }
            if (row.size() > best.size()) {
                best = row;
            }
        }
        if (best.size() < 2 || best.size() > 3) {
            return new ArrayList<>();
        }
        best.sort((a, b) -> a.cx - b.cx);
        return best;
    }

    /** Every row of two or three, from the top down. */
    private static List<List<Disc>> rows(List<Disc> all) {
        List<Disc> left = new ArrayList<>(all);
        left.sort((a, b) -> a.cy - b.cy);
        List<List<Disc>> rows = new ArrayList<>();
        while (!left.isEmpty()) {
            Disc first = left.get(0);
            List<Disc> row = new ArrayList<>();
            for (Disc other : left) {
                if (inRow(first, other)) {
                    row.add(other);
                }
            }
            left.removeAll(row);
            if (row.size() == 2 || row.size() == 3) {
                row.sort((a, b) -> a.cx - b.cx);
                rows.add(row);
            }
        }
        return rows;
    }

    private static boolean inRow(Disc first, Disc other) {
        return Math.abs(other.cy - first.cy) <= first.r / 8
                && Math.abs(other.r - first.r) <= first.r / 12 + 1;
    }

    private static Pic cut(Pic s, Disc d) {
        int n = d.r * 2 + 1;
        // 0 inside and undecided, 1 differs from the disc, 2 disc reached from the rim, 3 outside
        byte[] kind = new byte[n * n];
        int rim = d.r - 2;
        for (int i = 0; i < kind.length; i++) {
            int x = i % n - d.r;
            int y = i / n - d.r;
            int p = at(s, d.cx + x, d.cy + y);
            // Where Android puts the battery badge: centred above the disc, 0.41 of its radius.
            double badge = Math.hypot(x, y + d.r * 1.126);
            if (x * x + y * y > rim * rim || badge < d.r * 0.42) {
                kind[i] = 3;
            } else if (!same(p, d.color)) {
                kind[i] = 1;
            }
        }
        int[] stack = new int[n * n];
        int depth = 0;
        for (int i = 0; i < kind.length; i++) {
            if (kind[i] == 0 && touches(kind, n, i, (byte) 3)) {
                kind[i] = 2;
                stack[depth++] = i;
            }
        }
        while (depth > 0) {
            int i = stack[--depth];
            for (int j : new int[] {i - 1, i + 1, i - n, i + n}) {
                if (j >= 0 && j < kind.length && kind[j] == 0) {
                    kind[j] = 2;
                    stack[depth++] = j;
                }
            }
        }
        boolean[] keep = largest(kind, n, stack);
        if (keep == null) {
            return null;
        }
        // Twice over: once to drop single stray pixels, once for a soft edge that only goes inwards.
        int[] around = around(keep, n);
        for (int i = 0; i < keep.length; i++) {
            keep[i] = around[i] >= 13;
        }
        around = around(keep, n);
        int[] out = new int[n * n];
        for (int i = 0; i < out.length; i++) {
            int alpha = keep[i] ? Math.max(0, Math.min(255, (around[i] - 9) * 255 / 9)) : 0;
            out[i] = alpha << 24 | at(s, d.cx - d.r + i % n, d.cy - d.r + i / n) & 0xFFFFFF;
        }
        return trim(new Pic(n, n, out));
    }

    /** For each pixel, how many of the 25 around it are kept. */
    private static int[] around(boolean[] keep, int n) {
        int[] sums = new int[keep.length];
        for (int i = 0; i < sums.length; i++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int x = i % n + dx;
                    int y = i / n + dy;
                    if (x >= 0 && y >= 0 && x < n && y < n && keep[y * n + x]) {
                        sums[i]++;
                    }
                }
            }
        }
        return sums;
    }

    private static boolean touches(byte[] kind, int n, int i, byte what) {
        int x = i % n;
        int y = i / n;
        return x > 0 && kind[i - 1] == what || x < n - 1 && kind[i + 1] == what
                || y > 0 && kind[i - n] == what || y < n - 1 && kind[i + n] == what;
    }

    /** The biggest object on the disc plus anything at least a tenth of its size. */
    private static boolean[] largest(byte[] kind, int n, int[] stack) {
        int[] group = new int[kind.length];
        int[] sizes = new int[kind.length + 1];
        int groups = 0;
        for (int start = 0; start < kind.length; start++) {
            if (kind[start] > 1 || group[start] != 0) {
                continue;
            }
            groups++;
            int depth = 0;
            stack[depth++] = start;
            group[start] = groups;
            while (depth > 0) {
                int i = stack[--depth];
                sizes[groups]++;
                for (int j : new int[] {i - 1, i + 1, i - n, i + n}) {
                    if (j >= 0 && j < kind.length && kind[j] <= 1 && group[j] == 0) {
                        group[j] = groups;
                        stack[depth++] = j;
                    }
                }
            }
        }
        int most = 0;
        for (int size : sizes) {
            most = Math.max(most, size);
        }
        if (most < kind.length / 50) {
            return null;
        }
        boolean[] keep = new boolean[kind.length];
        for (int i = 0; i < keep.length; i++) {
            keep[i] = group[i] != 0 && sizes[group[i]] * 10 >= most;
        }
        return keep;
    }

    /** Cuts away the empty border, or returns null when nothing is left. */
    static Pic trim(Pic p) {
        int left = p.w;
        int right = -1;
        int top = p.h;
        int bottom = -1;
        for (int i = 0; i < p.px.length; i++) {
            if (p.px[i] >>> 24 > 32) {
                left = Math.min(left, i % p.w);
                right = Math.max(right, i % p.w);
                top = Math.min(top, i / p.w);
                bottom = Math.max(bottom, i / p.w);
            }
        }
        if (right < left) {
            return null;
        }
        int w = right - left + 1;
        int h = bottom - top + 1;
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            System.arraycopy(p.px, (top + y) * p.w + left, out, y * w, w);
        }
        return new Pic(w, h, out);
    }

    static Pic beside(Pic a, Pic b) {
        int gap = Math.max(1, (a.w + b.w) / 24);
        int w = a.w + gap + b.w;
        int h = Math.max(a.h, b.h);
        int[] out = new int[w * h];
        put(a, out, w, 0, (h - a.h) / 2);
        put(b, out, w, a.w + gap, (h - b.h) / 2);
        return new Pic(w, h, out);
    }

    private static void put(Pic from, int[] out, int w, int x, int y) {
        for (int row = 0; row < from.h; row++) {
            System.arraycopy(from.px, row * from.w, out, (y + row) * w + x, from.w);
        }
    }

    /**
     * Turns a picture into shades of one colour. Android paints a tile icon in a single colour but
     * keeps its transparency, so dark parts become solid and light parts see-through. On the light
     * circle of an active tile that looks like the picture in grey. A flat picture stays flat.
     */
    static int[] shades(int[] px) {
        int[] light = new int[px.length];
        int count = 0;
        for (int p : px) {
            if (p >>> 24 > 200) {
                light[count++] = luminance(p);
            }
        }
        int[] sorted = Arrays.copyOf(light, count);
        Arrays.sort(sorted);
        int dark = count == 0 ? 0 : sorted[count / 20];
        int bright = count == 0 ? 0 : sorted[count - 1 - count / 20];
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            float t = bright - dark < 12 ? 0
                    : Math.max(0, Math.min(1, (luminance(px[i]) - dark) / (float) (bright - dark)));
            out[i] = Math.round((px[i] >>> 24) * (1 - 0.45f * t)) << 24 | 0xFFFFFF;
        }
        return out;
    }

    private static int luminance(int p) {
        return ((p >> 16 & 255) * 54 + (p >> 8 & 255) * 183 + (p & 255) * 19) >> 8;
    }
}
