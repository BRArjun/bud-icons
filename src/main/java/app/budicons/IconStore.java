package app.budicons;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Which icon belongs to which earbuds. Keyed by Bluetooth address, kept in the app's private storage. */
final class IconStore {
    /** Icons are square with transparency. */
    static final int SIZE = 144;

    /** Big enough to take a phone screenshot as it is, which finding the buds in it relies on. */
    private static final int LARGEST = 3600;

    private static final String CUSTOM = "custom";
    /** Set when you ask for the phone's own icon, so that a picture found later does not replace it. */
    private static final String NONE = "none";
    /** Kinds of file: a one-colour icon, the same in full colour, and what the phone itself holds. */
    private static final String ICON = "";
    private static final String COLOR = "_color";
    private static final String PHONE = "_phone";
    /** A larger copy that versions 1.4 and 1.5 kept for their widget. */
    private static final String LARGE = "_large";
    /** The left bud, the right bud and the case on their own, for the picture widget. */
    private static final String[] PARTS = {"_left", "_right", "_case"};
    private static final int CASE = 2;
    private static final int PART_SIZE = 320;
    private final Context context;
    private final SharedPreferences prefs;

    IconStore(Context context) {
        this.context = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        this.prefs = this.context.getSharedPreferences("icons", Context.MODE_PRIVATE);
    }

    /** One pair of earbuds with a chosen icon. */
    static final class Entry {
        final String address;
        final String name;
        final byte[] png;
        /** True for a picture to show in its own colours, false for an icon to recolour. */
        final boolean color;

        Entry(String address, String name, byte[] png, boolean color) {
            this.address = address;
            this.name = name;
            this.png = png;
            this.color = color;
        }
    }

    boolean has(String address) {
        String icon = prefs.getString("icon." + address, null);
        return icon == null ? hasPhonePicture(address) : !NONE.equals(icon);
    }

    /** True once you chose something for these earbuds, their stock shape included. */
    boolean decided(String address) {
        return prefs.contains("icon." + address) || hasPhonePicture(address);
    }

    /** True once the module has fetched the phone's own picture of these earbuds. */
    boolean hasPhonePicture(String address) {
        return file(address, PHONE).exists();
    }

    void setShape(String address, String name, Shape shape) {
        save(address, name, shape.name());
    }

    /**
     * Uses a picture for these earbuds. From a screenshot of the Device details screen it takes the
     * two buds. Returns true when it did.
     */
    boolean setPicture(String address, String name, Uri picture) throws IOException {
        return setPicture(address, name, decode(picture));
    }

    boolean setPicture(String address, String name, Bitmap picture) throws IOException {
        List<Cutout.Pic> parts = Cutout.parts(pic(picture));
        if (parts.isEmpty() && picture.getHeight() > picture.getWidth() * 1.8f) {
            throw new IOException("I can't find two earbuds in this screenshot. It has to be the "
                    + "original, taken while Device details shows both");
        }
        Cutout.Pic found = parts.isEmpty() ? fromPicture(picture) : Cutout.pair(parts);
        if (found == null) {
            throw new IOException("The picture is one flat colour, so there is no shape to use");
        }
        setBuds(address, name, parts.isEmpty() ? List.of(found) : parts);
        return !parts.isEmpty();
    }

    /** Keeps pictures that have been cut out already: left, case and right, or fewer of them. */
    void setBuds(String address, String name, List<Cutout.Pic> parts) throws IOException {
        Bitmap color = fit(Cutout.pair(parts), SIZE);
        writeParts(address, ICON, parts.size() < 2 ? null : parts.get(0),
                parts.size() < 2 ? null : parts.get(parts.size() - 1),
                parts.size() < 3 ? null : parts.get(1));
        write(address, COLOR, color);
        file(address, LARGE).delete();
        write(address, ICON, shades(color));
        save(address, name, CUSTOM);
    }

    private void writeParts(String address, String kind, Cutout.Pic... parts) throws IOException {
        for (int i = 0; i < PARTS.length; i++) {
            if (parts[i] != null) {
                write(address, kind + PARTS[i], fit(parts[i],
                        Math.min(PART_SIZE, Math.max(parts[i].w, parts[i].h))));
            } else if (i != CASE || parts[0] == null) {
                // A page that shows only the buds this time is no reason to forget the case.
                file(address, kind + PARTS[i]).delete();
            }
        }
    }

    /** What the picture widget shows for one pair. Each may be missing. */
    static final class Photos {
        /** In the order left, right, case. */
        final Bitmap[] parts = new Bitmap[PARTS.length];
        /** Both buds in one picture. */
        Bitmap pair;
    }

    /** The pictures of these earbuds, or null when their icon is a drawing. */
    Photos photos(String address) {
        String icon = address == null ? NONE : prefs.getString("icon." + address, null);
        if (icon != null && !CUSTOM.equals(icon)) {
            return null;
        }
        String kind = icon == null ? PHONE : ICON;
        Photos photos = new Photos();
        for (int i = 0; i < PARTS.length; i++) {
            photos.parts[i] = read(address, kind + PARTS[i]);
        }
        List<Cutout.Pic> buds = null;
        if (photos.parts[0] != null && photos.parts[1] != null) {
            buds = new ArrayList<>();
            buds.add(Cutout.trim(pic(photos.parts[0])));
            buds.add(Cutout.trim(pic(photos.parts[1])));
        } else {
            // Kept by an earlier version, which saved both buds in one picture and no case.
            photos.pair = icon == null ? null : read(address, LARGE);
            photos.pair = photos.pair != null ? photos.pair : color(address);
            if (photos.pair == null) {
                return null;
            }
            buds = Cutout.split(pic(photos.pair));
            for (int i = 0; buds != null && i < 2; i++) {
                photos.parts[i] = fit(buds.get(i), Math.max(buds.get(i).w, buds.get(i).h));
            }
        }
        if (photos.pair == null) {
            Cutout.Pic both = Cutout.pair(buds);
            photos.pair = fit(both, Math.min(PART_SIZE, Math.max(both.w, both.h)));
        }
        return photos;
    }

    /** Goes back to the pictures the phone holds, where the module has fetched them. */
    void usePhonePicture(String address) {
        prefs.edit().remove("icon." + address).commit();
        changed();
    }

    /** Keeps what the module read from the phone's Bluetooth records. */
    void setPhonePicture(String address, String name, byte[] left, byte[] right, byte[] main,
            byte[] box) throws IOException {
        List<Cutout.Pic> parts = new ArrayList<>();
        for (byte[] png : new byte[][] {left, right}) {
            Cutout.Pic part = part(png);
            if (part != null) {
                parts.add(part);
            }
        }
        Cutout.Pic whole = part(main);
        if (parts.size() < 2 && whole != null) {
            parts.clear();
            parts.add(whole);
        }
        if (parts.isEmpty()) {
            return;
        }
        write(address, PHONE, fit(Cutout.pair(parts), SIZE));
        writeParts(address, PHONE, parts.size() < 2 ? null : parts.get(0),
                parts.size() < 2 ? null : parts.get(1), part(box));
        prefs.edit().putString("name." + address, name).commit();
        changed();
    }

    private static Cutout.Pic part(byte[] png) {
        Bitmap bitmap = png == null ? null : BitmapFactory.decodeByteArray(png, 0, png.length);
        return bitmap == null ? null : Cutout.trim(pic(bitmap));
    }

    private Bitmap decode(Uri picture) throws IOException {
        return ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(context.getContentResolver(), picture),
                (decoder, info, source) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (longest > LARGEST) {
                        float scale = (float) LARGEST / longest;
                        decoder.setTargetSize(
                                Math.max(1, Math.round(info.getSize().getWidth() * scale)),
                                Math.max(1, Math.round(info.getSize().getHeight() * scale)));
                    }
                });
    }

    private void write(String address, String kind, Bitmap bitmap) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file(address, kind))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void save(String address, String name, String icon) {
        prefs.edit().putString("icon." + address, icon).putString("name." + address, name).commit();
        NewPairs.withdraw(context, address);
        changed();
    }

    /** Back to the icon Nothing OS shows by itself. */
    void clear(String address) {
        prefs.edit().putString("icon." + address, NONE).commit();
        file(address, ICON).delete();
        file(address, COLOR).delete();
        file(address, LARGE).delete();
        for (String part : PARTS) {
            file(address, part).delete();
        }
        changed();
    }

    private void changed() {
        context.getContentResolver().notifyChange(IconProvider.URI, null);
        BudWidget.refresh(context);
    }

    /** The icon in one colour, for a tile that Android recolours, or null when there is none. */
    Bitmap bitmap(String address) {
        String icon = prefs.getString("icon." + address, null);
        if (icon == null) {
            Bitmap phone = read(address, PHONE);
            return phone == null ? null : shades(phone);
        }
        if (CUSTOM.equals(icon)) {
            return read(address, ICON);
        }
        for (Shape shape : Shape.values()) {
            if (shape.name().equals(icon)) {
                return render(context, shape);
            }
        }
        return null;
    }

    /** The picture in its own colours, or null when the icon is a shape or there is none. */
    Bitmap color(String address) {
        String icon = prefs.getString("icon." + address, null);
        return icon == null ? read(address, PHONE)
                : CUSTOM.equals(icon) ? read(address, COLOR) : null;
    }

    /** The built-in shape that you chose for these earbuds, or null for a picture or nothing. */
    Shape shape(String address) {
        String icon = prefs.getString("icon." + address, null);
        for (Shape shape : Shape.values()) {
            if (shape.name().equals(icon)) {
                return shape;
            }
        }
        return null;
    }

    /** The name these earbuds had when their icon was chosen, or null. */
    String name(String address) {
        return prefs.getString("name." + address, null);
    }

    /** Everything System UI needs: address, current name and icon of each pair that has one. */
    List<Entry> entries() {
        TreeSet<String> addresses = new TreeSet<>();
        for (String key : prefs.getAll().keySet()) {
            addresses.add(key.substring(key.indexOf('.') + 1));
        }
        List<Entry> result = new ArrayList<>();
        for (String address : addresses) {
            Bitmap color = color(address);
            Bitmap bitmap = color != null ? color : bitmap(address);
            if (bitmap == null) {
                continue;
            }
            String current = Buds.nameOf(context, address);
            String name = current != null ? current : prefs.getString("name." + address, "");
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, png);
            result.add(new Entry(address, name, png.toByteArray(), color != null));
        }
        return result;
    }

    private Bitmap read(String address, String kind) {
        try (InputStream in = new FileInputStream(file(address, kind))) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            return null;
        }
    }

    private File file(String address, String kind) {
        return new File(context.getFilesDir(), address.replace(':', '_') + kind + ".png");
    }

    static Cutout.Pic pic(Bitmap bitmap) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] px = new int[w * h];
        bitmap.getPixels(px, 0, w, 0, 0, w, h);
        return new Cutout.Pic(w, h, px);
    }

    static Bitmap shades(Bitmap color) {
        Cutout.Pic pic = pic(color);
        return Bitmap.createBitmap(Cutout.shades(pic.px), pic.w, pic.h, Bitmap.Config.ARGB_8888);
    }

    /** Centred on a square, with the longer side filling it. */
    private static Bitmap fit(Cutout.Pic pic, int size) {
        Bitmap from = Bitmap.createBitmap(pic.px, pic.w, pic.h, Bitmap.Config.ARGB_8888);
        float scale = (float) size / Math.max(pic.w, pic.h);
        float w = pic.w * scale;
        float h = pic.h * scale;
        // Halved step by step first, because one big reduction would leave a jagged edge.
        while (from.getWidth() > w * 2 && from.getHeight() > 1 && from.getWidth() > 1) {
            from = Bitmap.createScaledBitmap(
                    from, from.getWidth() / 2, Math.max(1, from.getHeight() / 2), true);
        }
        Bitmap square = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(square).drawBitmap(from, null,
                new RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2),
                new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return square;
    }

    static Bitmap render(Context context, Shape shape) {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Drawable drawable = context.getDrawable(shape.drawable).mutate();
        drawable.setBounds(0, 0, SIZE, SIZE);
        drawable.draw(new Canvas(bitmap));
        return bitmap;
    }

    /**
     * Any other picture. With a transparent background it keeps its own outline. A solid background
     * is removed, judged by the corners.
     */
    static Cutout.Pic fromPicture(Bitmap source) {
        Cutout.Pic pic = pic(source);
        int[] px = pic.px;
        int clear = 0;
        for (int p : px) {
            if (Color.alpha(p) < 32) {
                clear++;
            }
        }
        if (clear <= px.length / 50) {
            int[] corners = {px[0], px[pic.w - 1], px[(pic.h - 1) * pic.w], px[px.length - 1]};
            int r = 0, g = 0, b = 0;
            for (int c : corners) {
                r += Color.red(c) / 4;
                g += Color.green(c) / 4;
                b += Color.blue(c) / 4;
            }
            for (int i = 0; i < px.length; i++) {
                int far = Math.max(Math.abs(Color.red(px[i]) - r), Math.max(
                        Math.abs(Color.green(px[i]) - g), Math.abs(Color.blue(px[i]) - b)));
                int alpha = Math.max(0, Math.min(255, (far - 24) * 5));
                px[i] = alpha << 24 | px[i] & 0xFFFFFF;
            }
        }
        return Cutout.trim(pic);
    }
}
