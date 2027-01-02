package xy177.farmersfuturedelight.client.model;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;

import javax.annotation.Nullable;

/**
 * A match needs spatial evidence. A popular grey, or a large amount of it, is not evidence.
 */
final class OreBackdrop {
    private OreBackdrop() {
    }

    @Nullable
    static int[] extract(int[] ore, int[] base, int width, int height) {
        return extract(ore, new Base(base, width, height, width));
    }

    @Nullable
    static int[] extract(int[] ore, Base base) {
        int[] rock = base.pixels;
        if (ore.length != rock.length || ore.length != base.width * base.height) throw new IllegalArgumentException();
        int exact = 0;
        for (int i : base.sample) if (ore[i] == rock[i]) exact++;
        if (exact >= 8 && reliable(ore, base, 0, 0)) return mask(ore, base, 0, 0);

        // A colour cast can be a minority of all pixels. Vote only for small, coherent shifts.
        Int2IntOpenHashMap histogram = new Int2IntOpenHashMap();
        int best = 0, count = 0;
        for (int i : base.sample) {
            int d = delta(ore[i], rock[i]);
            if (!small(d, 24)) continue;
            int n = histogram.addTo(d, 1) + 1;
            if (n > count) {
                best = d;
                count = n;
            }
        }
        if (best != 0 && count >= 8 && reliable(ore, base, best, 0)) return mask(ore, base, best, 0);
        if (reliable(ore, base, best, 3)) return mask(ore, base, best, 3);
        return null;
    }

    // Signed channel differences, separated by guard bits so subtraction cannot borrow across channels.
    private static int delta(int a, int b) {
        return (((a >> 16 & 255) - (b >> 16 & 255)) << 20)
            + (((a >> 8 & 255) - (b >> 8 & 255)) << 10) + (a & 255) - (b & 255);
    }

    private static boolean small(int d, int tolerance) {
        if (tolerance == 0) return d == 0;
        return Math.abs(d << 22 >> 22) <= tolerance && Math.abs((d + 512) << 12 >> 22) <= tolerance
            && Math.abs((d + 524288) >> 20) <= tolerance;
    }

    private static boolean matches(int a, int b, int shift, int tolerance) {
        return (a >>> 24) == 255 && (b >>> 24) == 255 && small(delta(a, b) - shift, tolerance);
    }

    private static boolean reliable(int[] ore, Base base, int shift, int tolerance) {
        int w = (base.width + base.step - 1) / base.step, h = base.sample.length / w;
        boolean[] matched = new boolean[base.sample.length];
        int votes = score(ore, base, shift, tolerance, w, h, 0, 0, matched);
        if (votes < 12) return false;
        // Control for chance matches on low-colour textures, including repeated stone patterns.
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int control = score(ore, base, shift, tolerance, w, h, dx, dy, matched);
                if (votes < 2 * control + 6) return false;
            }
        }
        return true;
    }

    private static int score(int[] ore, Base base, int shift, int tolerance, int w, int h,
                             int dx, int dy, boolean[] matched) {
        int votes = 0;
        int[] sample = base.sample;
        for (int y = 0, i = 0; y < h; y++) {
            int row = ((y + dy + h) % h) * w;
            for (int x = 0; x < w; x++, i++) {
                int a = ore[sample[i]];
                matched[i] = matches(a, base.pixels[sample[row + (x + dx + w) % w]], shift, tolerance);
                if (!matched[i]) continue;
                // Both endpoints must have the same offset. Flat runs supply no gradient evidence.
                if (x > 0 && matched[i - 1] && !small(delta(a, ore[sample[i - 1]]), 6)) votes++;
                if (y == 0) continue;
                if (matched[i - w] && !small(delta(a, ore[sample[i - w]]), 6)) votes++;
                if (x > 0 && matched[i - w - 1] && !small(delta(a, ore[sample[i - w - 1]]), 6)) votes++;
                if (x + 1 < w && matched[i - w + 1] && !small(delta(a, ore[sample[i - w + 1]]), 6)) votes++;
            }
        }
        return votes;
    }

    private static int[] mask(int[] ore, Base base, int shift, int tolerance) {
        int[] layer = ore.clone();
        boolean foreground = false;
        int stoneResiduals = 0;
        int w = base.width, h = base.height;
        for (int i = 0; i < ore.length; i++) {
            if (!matches(ore[i], base.pixels[i], shift, tolerance)) {
                foreground |= (ore[i] >>> 24) != 0;
                if (stoneTone(ore[i]) && stoneTone(base.pixels[i])) stoneResiduals++;
                continue;
            }
            // Do not punch a single grey hole inside an otherwise continuous ore vein.
            int x = i % w, y = i / w;
            boolean isolated = x > 0 && y > 0 && x + 1 < w && y + 1 < h;
            for (int dy = -1; isolated && dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) continue;
                    int j = i + dy * w + dx;
                    if (matches(ore[j], base.pixels[j], shift, tolerance) || !small(delta(ore[i], ore[j]), 18)) {
                        isolated = false;
                        break;
                    }
                }
            }
            if (!isolated) layer[i] = 0;
        }
        if (!foreground) return null;
        // A reliable alignment can still leave an entire painted halo around the mineral.
        // Never introduce new differences or reinterpret a small number of grey details.
        if (stoneResiduals >= Math.max(8, ore.length / 16)) {
            int[] cleaned = neutralVeins(ore, w, h, layer);
            if (cleaned != null) return cleaned;
        }
        return contours(ore, base, layer, shift, tolerance) ? layer : null;
    }

    private static int peak(int c) {
        return Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
    }

    private static int chroma(int c) {
        return peak(c) - Math.min(c >> 16 & 255, Math.min(c >> 8 & 255, c & 255));
    }

    private static boolean stoneTone(int c) {
        int light = peak(c);
        return light >= 64 && light <= 180 && chroma(c) <= 14;
    }

    // Learn the mid-grey rock ramp from the ore itself. The 10th and 90th percentiles
    // exclude sparse highlights. Leave room for one extra shade of painted relief.
    @Nullable
    static int[] neutralVeins(int[] ore, int w, int h, @Nullable int[] difference) {
        if (ore.length != w * h || (difference != null && difference.length != ore.length))
            throw new IllegalArgumentException();
        int[] tones = new int[256];
        int rock = 0, sides = 0, strong = 0, faint = 0, nearGrey = 0;
        for (int i = 0; i < ore.length; i++) {
            int c = ore[i];
            if (c >>> 24 != 255) return null;
            int saturation = chroma(c);
            if (saturation >= 22 || peak(c) >= 190) strong++;
            if (saturation >= 4) faint++;
            else if (saturation > 0) nearGrey++;
            if (!stoneTone(c)) continue;
            tones[peak(c)]++;
            rock++;
            if (i < w) sides |= 1;
            if (i >= ore.length - w) sides |= 2;
            if (i % w == 0) sides |= 4;
            if (i % w == w - 1) sides |= 8;
        }
        if (faint < 4 || rock < Math.max(16, ore.length / 8) || Integer.bitCount(sides) < 2) return null;
        int low = 0, high = 255;
        for (int n = rock / 10; n >= tones[low]; low++) n -= tones[low];
        for (int n = rock / 10; n >= tones[high]; high--) n -= tones[high];
        if (high - low < 16) return null;
        // Some pale ores have a small but distinct colour gap above a strictly grey base.
        boolean pale = strong < 4 && nearGrey == 0;
        if (!pale && strong < 4) return null;
        int[] layer = new int[ore.length];
        int kept = 0, supported = 0, anchors = 0, removed = 0;
        for (int i = 0; i < ore.length; i++) {
            if (difference != null && difference[i] == 0) continue;
            int c = ore[i], light = peak(c), saturation = chroma(c);
            boolean background = pale ? saturation < 4 && stoneTone(c)
                : saturation <= 14 && light >= low - 21 && light <= high + 21;
            if (background) {
                removed++;
                continue;
            }
            layer[i] = c;
            kept++;
            if (saturation >= (pale ? 4 : 22) || light >= 190) anchors++;
        }
        int minRemoved = difference == null ? Math.max(16, ore.length / 8) : Math.max(8, ore.length / 16);
        if (anchors < 4 || removed < minRemoved) return null;
        // Demand coherent clumps rather than a scattering of coloured noise. A vein may
        // occupy most of the tile. White glints and dark outlines belong to the same clump.
        boolean core = false;
        for (int i = 0; i < layer.length; i++) {
            if (layer[i] == 0) continue;
            int x = i % w;
            boolean left = x > 0 && layer[i - 1] != 0;
            boolean up = i >= w && layer[i - w] != 0;
            if (left && up && layer[i - w - 1] != 0) core = true;
            if (left || up || (x + 1 < w && layer[i + 1] != 0)
                    || (i + w < layer.length && layer[i + w] != 0)) supported++;
        }
        return core && supported * 5 >= kept * 4 ? layer : null;
    }

    // Walk the eight-connected components without recursion. Isolated flecks and holes are
    // legitimate. A field of tiny, barely perceptible residuals is more likely a bad alignment.
    private static boolean contours(int[] ore, Base base, int[] layer, int shift, int tolerance) {
        int w = base.width, h = base.height;
        int[] queue = new int[layer.length];
        boolean[] seen = new boolean[layer.length];
        int weakSpecks = 0, total = 0;
        for (int start = 0; start < layer.length; start++) {
            if (layer[start] == 0 || seen[start]) continue;
            int end = 1;
            queue[0] = start;
            seen[start] = true;
            boolean weak = true;
            for (int head = 0; head < end; head++) {
                int i = queue[head], x = i % w, y = i / w;
                weak &= small(delta(ore[i], base.pixels[i]) - shift, 5);
                boolean boundary = false;
                for (int yy = Math.max(y - 1, 0); yy <= Math.min(y + 1, h - 1); yy++) {
                    for (int xx = Math.max(x - 1, 0); xx <= Math.min(x + 1, w - 1); xx++) {
                        int j = yy * w + xx;
                        if (layer[j] == 0) boundary = true;
                        else if (!seen[j]) {
                            queue[end++] = j;
                            seen[j] = true;
                        }
                    }
                }
                if (boundary && shift == 0 && tolerance == 0) {
                    layer[i] = recoverEdge(ore, base, layer, i, x, y);
                }
            }
            if (weak && end <= 2) weakSpecks += end;
            total += end;
        }
        return weakSpecks < 6 || weakSpecks * 2 < total;
    }

    // Only undo a baked edge if a neighbouring mineral colour reproduces the sample as a
    // mixture with this exact underlying stone pixel, in all three channels. Leave greys alone.
    private static int recoverEdge(int[] ore, Base base, int[] layer, int i, int x, int y) {
        int c = ore[i], b = base.pixels[i], w = base.width;
        int r = (c >> 16 & 255) - (b >> 16 & 255);
        int g = (c >> 8 & 255) - (b >> 8 & 255);
        int blue = (c & 255) - (b & 255);
        int chroma = Math.max(r, Math.max(g, blue)) - Math.min(r, Math.min(g, blue));
        if (chroma < 5 || chroma > 100) return c;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int j = i + dy * w + dx;
                if (x + dx < 0 || x + dx >= w || y + dy < 0 || y + dy >= base.height || layer[j] == 0) continue;
                int f = ore[j];
                int fr = (f >> 16 & 255) - (b >> 16 & 255);
                int fg = (f >> 8 & 255) - (b >> 8 & 255);
                int fb = (f & 255) - (b & 255);
                int norm = fr * fr + fg * fg + fb * fb;
                if (norm < 1600) continue;
                int a = ((fr * r + fg * g + fb * blue) * 255 + norm / 2) / norm;
                if (a < 20 || a > 190) continue;
                if (Math.abs(fr * a - r * 255) <= 384 && Math.abs(fg * a - g * 255) <= 384
                    && Math.abs(fb * a - blue * 255) <= 384) return a << 24 | f & 0xffffff;
            }
        }
        return c;
    }

    static int[] resize(int[] source, int size, int target) {
        if (size == target) return source;
        int[] out = new int[target * target];
        for (int y = 0; y < target; y++) {
            int row = y * size / target * size;
            for (int x = 0; x < target; x++) out[y * target + x] = source[row + x * size / target];
        }
        return out;
    }

    static int[] compose(int[] layer, int[] deep) {
        int[] out = new int[layer.length];
        for (int i = 0; i < layer.length; i++) {
            int c = layer[i], a = c >>> 24, b = deep[i];
            if (a == 0) out[i] = b;
            else if (a == 255) out[i] = c;
            else {
                int rgb = 0;
                for (int bit = 0; bit <= 16; bit += 8) {
                    rgb |= (((c >> bit & 255) * a + (b >> bit & 255) * (255 - a) + 127) / 255) << bit;
                }
                out[i] = 0xff000000 | rgb;
            }
        }
        return out;
    }

    static final class Base {
        final int[] pixels;
        final int width, height, step;
        final int[] sample;

        Base(int[] pixels, int width, int height, int nativeSize) {
            this.pixels = pixels;
            this.width = width;
            this.height = height;
            // Nearest-neighbour expansion must not manufacture extra votes. Bound the cost of
            // comparing offsets on HD packs, but always produce the mask at full resolution.
            step = Math.max((width + 127) / 128, Math.max(1, width / nativeSize));
            int columns = (width + step - 1) / step;
            sample = new int[columns * ((height + step - 1) / step)];
            int n = 0;
            for (int y = 0; y < height; y += step) {
                for (int x = 0; x < width; x += step) {
                    sample[n++] = Math.min(y + step / 2, height - 1) * width + Math.min(x + step / 2, width - 1);
                }
            }
        }
    }
}
