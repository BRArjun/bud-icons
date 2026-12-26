package app.budicons;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.appwidget.AppWidgetManager;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.Date;
import java.util.List;

/** Lists the paired earbuds and lets you choose an icon for each. */
public final class MainActivity extends Activity {
    /** Set by the widget: the address of the pair whose equalizer to open. */
    static final String OPEN_EQ = "app.budicons.EQ";
    private static final int PICK_PICTURE = 1;
    private static final int GET_PICTURE = 2;
    private IconStore store;
    private LinearLayout list;
    private String pickingAddress;
    private String pickingName;
    /** A picture sent here with Share, until you say which earbuds it is for. */
    private Uri shared;
    private EqSheet sheet;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new IconStore(this);
        if (state != null) {
            pickingAddress = state.getString("address");
            pickingName = state.getString("name");
            if (state.getString("eq") != null && Buds.allowed(this)) {
                equalizer(state.getString("eq"), state.getString("eqName"));
            }
        } else if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
            shared = getIntent().getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        } else if (getIntent().getStringExtra(OPEN_EQ) != null) {
            String name = Buds.nameOf(this, getIntent().getStringExtra(OPEN_EQ));
            if (name != null) {
                equalizer(getIntent().getStringExtra(OPEN_EQ), name);
            }
        }
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int side = dp(20);
        list.setPadding(side, side, side, side);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(scroll);
        if (!Buds.allowed(this)) {
            requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, 0);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("address", pickingAddress);
        state.putString("name", pickingName);
        if (sheet != null && sheet.isShowing()) {
            state.putString("eq", sheet.address());
            state.putString("eqName", sheet.name());
        }
    }

    @Override
    protected void onPause() {
        LevelService.listen(null);
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        BudWidget.refresh(getApplicationContext());
        PlugService.sync(getApplicationContext());
    }

    @Override
    protected void onDestroy() {
        if (sheet != null) {
            sheet.setOnDismissListener(null);
            sheet.dismiss();
        }
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
        PlugService.sync(this);
        LevelService.listen(this::show);
        Buds.connected(this, connected -> {
            BluetoothDevice device = EarTileService.pick(connected, store);
            if (device != null) {
                LevelService.soon(this, device);
            }
        });
        if (shared != null && Buds.allowed(this)) {
            Uri picture = shared;
            shared = null;
            useFor(picture);
        }
    }

    /** Asks which earbuds a shared picture is for, unless there is only one pair. */
    private void useFor(Uri picture) {
        List<BluetoothDevice> paired = Buds.paired(this);
        if (paired.size() == 1) {
            use(paired.get(0).getAddress(), Buds.name(paired.get(0)), picture);
        } else if (!paired.isEmpty()) {
            String[] names = new String[paired.size()];
            for (int i = 0; i < names.length; i++) {
                names[i] = Buds.name(paired.get(i));
            }
            new AlertDialog.Builder(this).setTitle("Which earbuds is this for?")
                    .setItems(names, (d, i) ->
                            use(paired.get(i).getAddress(), names[i], picture))
                    .show();
        }
    }

    private void show() {
        list.removeAllViews();
        if (!Buds.allowed(this)) {
            text("Bud Icons needs the Nearby devices permission to see your earbuds.", 16, 1f);
            button("Allow", v -> requestPermissions(
                    new String[] {Manifest.permission.BLUETOOTH_CONNECT}, 0));
            return;
        }
        text("Icon and equalizer for each pair", 22, 1f);
        List<BluetoothDevice> paired = Buds.paired(this);
        if (paired.isEmpty()) {
            text("No paired earbuds found. Turn Bluetooth on, or pair them first.", 16, 0.7f);
        }
        for (BluetoothDevice device : paired) {
            row(device.getAddress(), Buds.name(device));
        }
        newPairs();
        text("Equalizer", 18, 1f);
        text("Tap EQ next to a pair. Each pair keeps its own curve, and it comes on by itself when "
                + "that pair connects. If the earbuds' own app has an equalizer, set that one to "
                + "flat, because the two add up.", 14, 0.7f);
        text("Tile without root", 18, 1f);
        text("Adds a second tile with your icon, the name and the battery. Android shows a picture "
                + "there in shades of one colour. Tap the tile to switch Bluetooth, hold it for "
                + "Device details.", 14, 0.7f);
        button("Add the Earbuds tile", v -> addTile(EarTileService.class,
                R.string.tile_name, R.drawable.bud_tips));
        text("Home screen widget", 18, 1f);
        text("The slice behind the left bud, the right bud and the case is its battery. While "
                + "they aren't connected, only their outlines are left. A faded one isn't telling "
                + "its level now, so the slice is the last one it told. The three dots switch the "
                + "equalizer: filled is on, hollow is off.\n\nSeparate levels need "
                + "earbuds that tell them, such as many from OPPO, OnePlus and realme. Others show "
                + "one level for the pair. The earbuds talk to one app at a time, so close their "
                + "own app if the levels don't come.", 14, 0.7f);
        button("Add the widget", v -> addWidget(BudWidget.class));
        text("The same widget also comes with the pictures of your earbuds and their case. A pair "
                + "without a picture shows the drawings there too." + missingCase(paired), 14, 0.7f);
        button("Add the picture widget", v -> addWidget(PhotoWidget.class));
        text("Wired headphones", 18, 1f);
        text("A tile and a widget just for looks. The tile lights up while headphones are plugged "
                + "in, and holding it opens the sound settings.", 14, 0.7f);
        button("Add the wired tile", v -> addTile(WiredTileService.class,
                R.string.wired_name, R.drawable.wired_earphones));
        button("Add the wired widget", v -> addWidget(WiredWidget.class));
        followPlug();
        text("Nothing's own Bluetooth tile", 18, 1f);
        long asked = IconProvider.lastAsked(this);
        text(asked == 0
                ? "Not linked. This needs root and LSPosed. After turning the module on, restart "
                        + "System UI, open Quick Settings once and come back here."
                : "Linked. System UI last asked for your icons at "
                        + DateFormat.getTimeFormat(this).format(new Date(asked))
                        + ". Pictures show there in their own colours.", 14, 0.7f);
        text("About", 18, 1f);
        text("An independent app, not made or endorsed by Nothing or OPPO.", 14, 0.7f);
        button("Credits", v -> new AlertDialog.Builder(this).setTitle("Credits")
                .setMessage(R.string.credits).setPositiveButton("Close", null).show());
    }

    /** Versions before 1.9 didn't keep the picture of the case, so it has to be fetched once more. */
    private String missingCase(List<BluetoothDevice> paired) {
        for (BluetoothDevice device : paired) {
            IconStore.Photos photos = store.photos(device.getAddress());
            if (photos != null && photos.parts[BudLevels.CASE] == null) {
                return "\n\nThere is no picture of the case of " + Buds.name(device) + " yet. "
                        + "With them connected, tap them above and then Get the picture from my "
                        + "phone.";
            }
        }
        return "";
    }

    /** The switch that lets the wired widget follow the plug, at the cost of a notification. */
    private void followPlug() {
        Switch follow = new Switch(this);
        follow.setText("Widget follows the plug");
        follow.setTextSize(16);
        follow.setMinHeight(dp(48));
        follow.setChecked(PlugService.on(this));
        follow.setOnCheckedChangeListener((v, now) -> PlugService.setOn(this, now));
        list.addView(follow, new LinearLayout.LayoutParams(-1, -2));
        text("The widget fades while nothing is plugged in. For that the app has to keep running, "
                + "so Android shows a notification while the widget is on your home screen. You "
                + "can hold that notification and switch it off, and the widget still works. With "
                + "this switch off, the widget always looks the same.", 14, 0.7f);
    }

    /** The switch that lets Bud Icons offer to get the picture of earbuds it hasn't seen. */
    private void newPairs() {
        text("Pictures for new earbuds", 18, 1f);
        boolean on = NewPairs.on(this);
        text("When earbuds without a picture connect, Bud Icons sends you one notification. Tap it "
                + "and say yes to Android, and the app gets the picture by itself. For this it "
                + "needs to send notifications.", 14, 0.7f);
        Switch offer = new Switch(this);
        offer.setText("Offer to get the picture");
        offer.setTextSize(16);
        offer.setMinHeight(dp(48));
        offer.setChecked(on);
        offer.setOnCheckedChangeListener((v, now) -> {
            NewPairs.setOn(this, now);
            show();
        });
        list.addView(offer, new LinearLayout.LayoutParams(-1, -2));
        if (on && !PictureService.mayNotify(this)) {
            text("Notifications are off for Bud Icons, so you won't see the offer.", 14, 1f);
            button("Notification settings", v -> startActivity(
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        }
    }

    private void row(String address, String name) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        Bitmap icon = store.bitmap(address);
        row.addView(badge(icon != null ? new android.graphics.drawable.BitmapDrawable(
                getResources(), icon) : null), new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView label = new TextView(this);
        LevelStore.Known known = new LevelStore(this).read(address);
        label.setText(name + (known.buds() ? "\n" + BudWidget.levels(known) : "") + "\n" + (icon != null ? "Tap to change" : "Stock shape. Tap to choose"));
        label.setTextSize(16);
        label.setPadding(dp(16), 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(eqButton(address, name));
        row.setOnClickListener(v -> choose(address, name));
        list.addView(row);
    }

    /** Filled while the equalizer is on for this pair. */
    private TextView eqButton(String address, String name) {
        boolean on = new EqStore(this).on(address);
        TextView view = new TextView(this);
        view.setText("EQ");
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(on ? 0xFF111111 : Color.WHITE);
        view.setContentDescription("Equalizer for " + name + (on ? ", on" : ", off"));
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(24));
        pill.setColor(on ? Color.WHITE : Color.TRANSPARENT);
        pill.setStroke(dp(1), on ? Color.WHITE : 0x66FFFFFF);
        view.setBackground(pill);
        view.setMinWidth(dp(64));
        view.setMinHeight(dp(48));
        view.setOnClickListener(v -> equalizer(address, name));
        return view;
    }

    private void equalizer(String address, String name) {
        sheet = new EqSheet(this, address, name);
        sheet.setOnDismissListener(d -> show());
        sheet.show();
    }

    /** The icon as an active tile shows it: dark on a light circle. */
    private ImageView badge(Drawable icon) {
        ImageView view = new ImageView(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(icon != null ? Color.WHITE : Color.DKGRAY);
        view.setBackground(circle);
        int pad = dp(14);
        view.setPadding(pad, pad, pad, pad);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(0xFF111111);
            view.setImageDrawable(icon);
        }
        return view;
    }

    private void choose(String address, String name) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(12), dp(12), 0);
        Button real = new Button(this);
        real.setText("Get the picture from my phone");
        real.setAllCaps(false);
        body.addView(real);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        body.addView(grid);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(name)
                .setView(scroll)
                .setNeutralButton("Use a picture", (d, w) -> pickPicture(address, name))
                .setNegativeButton("Stock shape", (d, w) -> {
                    store.clear(address);
                    show();
                })
                .create();
        real.setOnClickListener(v -> {
            dialog.dismiss();
            if (store.hasPhonePicture(address)) {
                store.usePhonePicture(address);
                show();
            } else {
                pickingAddress = address;
                pickingName = name;
                startActivityForResult(PictureActivity.intent(this, address, false), GET_PICTURE);
            }
        });
        for (Shape shape : Shape.values()) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(6), dp(8), dp(6), dp(8));
            cell.addView(badge(getDrawable(shape.drawable)),
                    new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView title = new TextView(this);
            title.setText(shape.title);
            title.setTextSize(12);
            title.setGravity(Gravity.CENTER);
            cell.addView(title, new LinearLayout.LayoutParams(dp(84), dp(32)));
            cell.setOnClickListener(v -> {
                store.setShape(address, name, shape);
                dialog.dismiss();
                show();
            });
            grid.addView(cell);
        }
        dialog.show();
    }

    /** The way that always works, for when the app couldn't get the picture by itself. */
    private void explainScreenshot(String address, String name) {
        new AlertDialog.Builder(this)
                .setTitle("Use a screenshot instead")
                .setMessage("Bud Icons couldn't get the picture by itself. If the Device details "
                        + "page shows both buds, a screenshot of it works too.\n\n1. Connect the "
                        + "earbuds, open Bluetooth settings and tap the gear next to them.\n2. Take "
                        + "a screenshot while both buds show.\n3. Come back here and choose it.")
                .setPositiveButton("Choose screenshot", (d, w) -> pickPicture(address, name))
                .setNeutralButton("Bluetooth settings", (d, w) -> startActivity(
                        new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
                .show();
    }

    private void pickPicture(String address, String name) {
        pickingAddress = address;
        pickingName = name;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_PICTURE);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == GET_PICTURE && result == PictureActivity.RESULT_NOT_FOUND
                && pickingAddress != null) {
            explainScreenshot(pickingAddress, pickingName);
        }
        Uri picture = data == null ? null : data.getData();
        if (request != PICK_PICTURE || result != RESULT_OK || picture == null
                || pickingAddress == null) {
            return;
        }
        use(pickingAddress, pickingName, picture);
    }

    private void use(String address, String name, Uri picture) {
        try {
            boolean found = store.setPicture(address, name, picture);
            Toast.makeText(this, found ? "Found both buds in the screenshot" : "Picture saved",
                    Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            Toast.makeText(this, "Couldn't use that picture. " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
        show();
    }

    private void addTile(Class<?> service, int name, int icon) {
        getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this, service), getString(name),
                Icon.createWithResource(this, icon), getMainExecutor(), code -> {});
    }

    private void addWidget(Class<?> provider) {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(
                new ComponentName(this, provider), null, null)) {
            Toast.makeText(this, "Hold an empty spot on the home screen, tap Widgets and look for "
                    + "Bud Icons", Toast.LENGTH_LONG).show();
        }
    }

    private void text(String words, int size, float alpha) {
        TextView view = new TextView(this);
        view.setText(words);
        view.setTextSize(size);
        view.setAlpha(alpha);
        view.setPadding(0, dp(size >= 18 ? 18 : 4), 0, dp(4));
        list.addView(view);
    }

    private void button(String words, View.OnClickListener action) {
        Button view = new Button(this);
        view.setText(words);
        view.setAllCaps(false);
        view.setOnClickListener(action);
        list.addView(view, new LinearLayout.LayoutParams(-2, -2));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
