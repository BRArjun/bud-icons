package app.budicons;

import android.bluetooth.BluetoothClass;

import java.util.Locale;

/** The built-in icons. The names are saved in preferences, so do not rename them. */
enum Shape {
    TIPS("In-ear buds", R.drawable.bud_tips, R.drawable.part_tips_left, R.drawable.part_tips_right),
    STEM("Long stems", R.drawable.bud_stem, R.drawable.part_stem_left, R.drawable.part_stem_right),
    ROUND("Round buds", R.drawable.bud_round,
            R.drawable.part_round_left, R.drawable.part_round_right),
    HOOK("Ear hooks", R.drawable.bud_hook, R.drawable.part_hook_left, R.drawable.part_hook_right),
    NECKBAND("Neckband", R.drawable.bud_neckband, 0, 0),
    HEADPHONES("Headphones", R.drawable.bud_headphones, 0, 0),
    SPEAKER("Speaker", R.drawable.bud_speaker, 0, 0),
    CASE("Buds and case", R.drawable.bud_case,
            R.drawable.part_tips_left, R.drawable.part_tips_right);

    final String title;
    final int drawable;
    /** One bud each for the widget, or 0 for a kind that is one piece. */
    final int left;
    final int right;

    Shape(String title, int drawable, int left, int right) {
        this.title = title;
        this.drawable = drawable;
        this.left = left;
        this.right = right;
    }

    /**
     * The likely shape of a device you chose none for. Bluetooth tells speakers apart from things
     * you wear, but not headphones from earbuds, so for those only the name can help.
     */
    static Shape guess(BluetoothClass type, String name, boolean separate) {
        switch (type == null ? 0 : type.getDeviceClass()) {
            case BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER:
            case BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO:
            case BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO:
            case BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO:
            case BluetoothClass.Device.AUDIO_VIDEO_SET_TOP_BOX:
            case BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER:
                return separate ? TIPS : SPEAKER;
            default:
        }
        String words = String.valueOf(name).toLowerCase(Locale.ROOT);
        if (separate || words.matches(".*(bud|pod|tws|in-ear).*")) {
            return TIPS;
        }
        return words.matches(".*(headphone|over-ear|on-ear|(?<![a-z])wh-).*") ? HEADPHONES
                : words.matches(".*(speaker|soundbar|soundlink|boombox).*") ? SPEAKER
                : words.contains("neckband") ? NECKBAND : TIPS;
    }
}
