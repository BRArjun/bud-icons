package app.budicons;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The equalizer of one device, on a sheet that slides up from the bottom. */
final class EqSheet extends Dialog {
    private final String address;
    private final String name;
    private final EqStore store;
    private float[] gains;
    private boolean connected;
    private LinearLayout sheet;
    private Switch power;
    private TextView status;
    private TextView readout;
    private EqGraph graph;
    private Button reach;

    EqSheet(Activity activity, String address, String name) {
        super(activity, R.style.Sheet);
        this.address = address;
        this.name = name;
        store = new EqStore(activity);
        gains = store.gains(address);
    }

    String address() {
        return address;
    }

    String name() {
        return name;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setLayout(-1, -1);
        getWindow().setDecorFitsSystemWindows(false);
        int side = dp(20);
        sheet = new LinearLayout(getContext());
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(side, 0, side, side);
        GradientDrawable paper = new GradientDrawable();
        paper.setColor(0xFF1C1C1E);
        float round = dp(28);
        paper.setCornerRadii(new float[] {round, round, round, round, 0, 0, 0, 0});
        sheet.setBackground(paper);
        sheet.setClickable(true);

        FrameLayout handle = new FrameLayout(getContext());
        View bar = new View(getContext());
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0x55FFFFFF);
        pill.setCornerRadius(dp(2));
        bar.setBackground(pill);
        handle.addView(bar, new FrameLayout.LayoutParams(dp(36), dp(4), Gravity.CENTER));
        handle.setOnTouchListener(this::pull);
        sheet.addView(handle, new LinearLayout.LayoutParams(-1, dp(32)));

        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(words(name, 20, 1f), new LinearLayout.LayoutParams(0, -2, 1));
        power = new Switch(getContext());
        power.setContentDescription("Equalizer for " + name);
        power.setOnClickListener(v -> turn(power.isChecked()));
        header.addView(power, new LinearLayout.LayoutParams(-2, dp(48)));
        sheet.addView(header);
        status = words("", 14, 0.7f);
        sheet.addView(status);
        readout = words("", 16, 1f);
        readout.setPadding(0, dp(16), 0, dp(4));
        sheet.addView(readout);

        graph = new EqGraph(getContext(), this::dragged);
        int room = getContext().getResources().getDisplayMetrics().heightPixels;
        sheet.addView(graph, new LinearLayout.LayoutParams(-1, Math.min(dp(260), room / 2)));

        LinearLayout buttons = new LinearLayout(getContext());
        buttons.addView(button("Reset to flat", v -> reset()));
        reach = button("", v -> {
            store.setAnnouncedOnly(!store.announcedOnly());
            EqService.sync(getContext());
            render();
        });
        buttons.addView(reach);
        sheet.addView(buttons);

        ScrollView scroll = new ScrollView(getContext());
        scroll.addView(sheet);
        FrameLayout screen = new FrameLayout(getContext());
        screen.addView(scroll, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        screen.setOnClickListener(v -> dismiss());
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, 0);
            sheet.setPadding(side, 0, side, side + bars.bottom);
            return insets;
        });
        setContentView(screen);
        render();
    }

    @Override
    protected void onStart() {
        super.onStart();
        EqService.listen(this::look);
        EqService.sync(getContext());
        look();
    }

    private void look() {
        connected = EqService.outputs.connected(getContext()).contains(address);
        render();
    }

    @Override
    protected void onStop() {
        EqService.listen(null);
        super.onStop();
    }

    private void turn(boolean on) {
        store.setOn(address, on);
        EqService.sync(getContext());
        look();
    }

    private void reset() {
        gains = new float[EqCurve.POINTS.length];
        store.setGains(address, gains);
        EqService.sync(getContext());
        render();
    }

    private void dragged(float[] changed, int point) {
        boolean moved = !java.util.Arrays.equals(changed, gains);
        gains = changed;
        if (moved && !store.on(address)) {
            // Shaping a curve that stays silent would be confusing.
            turn(true);
        }
        if (moved) {
            store.setGains(address, gains);
            EqService.sync(getContext());
        }
        if (point < 0) {
            render();
            return;
        }
        readout.setText(EqGraph.db(gains[point]) + " at " + EqCurve.hz(EqCurve.POINTS[point])
                + "Hz");
        graph.show(gains, store.on(address));
    }

    private void render() {
        if (graph == null) {
            return;
        }
        boolean on = store.on(address);
        power.setChecked(on);
        graph.show(gains, on);
        float down = -EqCurve.preamp(gains);
        readout.setText(down > 0
                ? "Overall " + EqGraph.db(down).substring(1) + " quieter, so boosts don't distort"
                : "Drag the points up or down");
        status.setText(!on ? "Off" : !connected ? "Starts when this device connects"
                : say(EqService.state(address)));
        reach.setText(store.announcedOnly() ? "Use on all sound" : "Try players only");
        reach.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private static String say(EqService.State state) {
        switch (state) {
            case ALL_SOUND:
                return "On for everything you play";
            case PLAYERS:
                return "On for players that announce themselves. Pause and restart the music";
            case TAKEN:
                return "Another equalizer app is in charge. Turn that one off";
            case REFUSED:
                return "This phone refused it for all sound. Try players only";
            default:
                return "Starts when music goes to this device";
        }
    }

    /** Pulling the handle down closes the sheet. */
    private float pulledFrom;

    private boolean pull(View handle, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pulledFrom = event.getRawY();
                handle.getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                sheet.setTranslationY(Math.max(0, event.getRawY() - pulledFrom));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (sheet.getTranslationY() > dp(90)) {
                    dismiss();
                } else {
                    sheet.animate().translationY(0);
                }
                return true;
            default:
                return true;
        }
    }

    private TextView words(String text, int size, float alpha) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setAlpha(alpha);
        view.setTextColor(Color.WHITE);
        return view;
    }

    private Button button(String text, View.OnClickListener action) {
        Button view = new Button(getContext());
        view.setText(text);
        view.setAllCaps(false);
        view.setOnClickListener(action);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }
}
