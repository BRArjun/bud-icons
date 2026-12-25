package app.budicons;

/** The built-in icons. The names are saved in preferences, so do not rename them. */
enum Shape {
    TIPS("In-ear buds", R.drawable.bud_tips),
    STEM("Long stems", R.drawable.bud_stem),
    ROUND("Round buds", R.drawable.bud_round),
    HOOK("Ear hooks", R.drawable.bud_hook),
    NECKBAND("Neckband", R.drawable.bud_neckband),
    HEADPHONES("Headphones", R.drawable.bud_headphones),
    CASE("Buds and case", R.drawable.bud_case);

    final String title;
    final int drawable;

    Shape(String title, int drawable) {
        this.title = title;
        this.drawable = drawable;
    }
}
