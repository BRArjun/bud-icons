package app.budicons;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.util.List;

/**
 * Gets the picture of one pair without a screenshot from you. Asks Android to share the screen,
 * opens the pair's Device details, lets PictureService take the buds from it and closes it again.
 * It has no screen of its own.
 */
public final class PictureActivity extends Activity {
    /** Ended without a picture, though everything was allowed. */
    static final int RESULT_NOT_FOUND = RESULT_FIRST_USER;
    private static final String ADDRESS = "address";
    /** Set when Bud Icons offered this, not when you asked for it in the app. */
    private static final String OFFERED = "offered";
    private static final int SHARE = 1;
    private static final int DETAILS = 2;

    private final Handler main = new Handler(Looper.getMainLooper());
    private String address;
    private String name;
    private boolean resumed;
    /** Waiting until Android's question about notifications is gone. */
    private boolean asking;
    /** Android's question about the screen is open. */
    private boolean asked;
    /** Device details covered this activity, so a return means that you closed it. */
    private boolean covered;
    private boolean opened;
    private PictureService.Job job;

    static Intent intent(Context context, String address, boolean offered) {
        return new Intent(context, PictureActivity.class)
                .putExtra(ADDRESS, address).putExtra(OFFERED, offered);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        address = getIntent().getStringExtra(ADDRESS);
        name = address == null ? null : Buds.nameOf(this, address);
        boolean offered = getIntent().getBooleanExtra(OFFERED, false);
        // Never over a picture you chose since the offer. A share doesn't survive a restart.
        if (state != null && state.getBoolean("opened")
                || offered && new IconStore(this).decided(address)) {
            finish();
            return;
        }
        if (name == null) {
            end(RESULT_CANCELED, "Turn Bluetooth on and connect the earbuds first");
            return;
        }
        asked = state != null && state.getBoolean("asked");
        if (!asked) {
            Buds.connected(this, this::begin);
        } // Otherwise Android's question is still open, and its answer comes to onActivityResult.
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("asked", asked);
        state.putBoolean("opened", opened);
    }

    private void begin(List<BluetoothDevice> connected) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        boolean here = false;
        for (BluetoothDevice device : connected) {
            here |= address.equals(device.getAddress());
        }
        if (!here) {
            // Without a connection the page has no separate pictures of the two buds.
            end(RESULT_CANCELED, "Connect " + name + " first, then try again");
        } else if (NewPairs.explained(this)) {
            prepare();
        } else {
            explain();
        }
    }

    private void explain() {
        new AlertDialog.Builder(this)
                .setTitle("Get the picture from your phone")
                .setMessage("Bud Icons opens the Device details page of " + name + ", takes the "
                        + "pictures of the buds and their case and closes the page again.\n\nAndroid will ask "
                        + "whether Bud Icons may share or record your screen, and warn you that an "
                        + "app can then see everything on it. That is true for the few seconds it "
                        + "takes, so leave the screen alone until the page closes. Only those "
                        + "pictures are kept, and nothing leaves your phone."
                        + (PictureService.mayNotify(this) ? "" : "\n\nIf it also asks about "
                        + "notifications: Android shows one while the screen is shared."))
                .setPositiveButton("Continue", (d, w) -> {
                    NewPairs.setExplained(this);
                    prepare();
                })
                .setNegativeButton("Cancel", (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .show();
    }

    /** The first notification channel makes Android ask about notifications. That comes first. */
    private void prepare() {
        boolean mayAsk = PictureService.createChannel(this) && !PictureService.mayNotify(this);
        asking = true;
        main.postDelayed(this::ask, mayAsk ? 1000 : 0);
    }

    private void ask() {
        if (!asking || !resumed || isFinishing()) {
            return; // onResume comes back here.
        }
        asking = false;
        asked = true;
        MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
        try {
            // The whole screen, because sharing one app would make you pick Settings from a list.
            startActivityForResult(Build.VERSION.SDK_INT >= 34
                    ? manager.createScreenCaptureIntent(
                            MediaProjectionConfig.createConfigForDefaultDisplay())
                    : manager.createScreenCaptureIntent(), SHARE);
        } catch (ActivityNotFoundException e) {
            end(RESULT_NOT_FOUND, "This phone doesn't let apps share the screen");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != SHARE) {
            return;
        }
        asked = false;
        if (result != RESULT_OK || data == null) {
            finish();
            return;
        }
        job = new PictureService.Job(address, name, result, data) {
            @Override
            void ready() {
                open();
            }

            @Override
            void ended(boolean found) {
                finishActivity(DETAILS);
                if (found) {
                    end(RESULT_OK, "Got the picture of " + name);
                } else {
                    end(RESULT_NOT_FOUND, "Couldn't find pictures of two buds on that page");
                }
            }
        };
        PictureService.start(this, job);
    }

    private void open() {
        if (isFinishing() || isDestroyed()) {
            PictureService.cancel(job);
            return;
        }
        opened = true;
        try {
            startActivityForResult(DetailsActivity.intent(this, address), DETAILS);
        } catch (ActivityNotFoundException | SecurityException e) {
            PictureService.cancel(job);
            end(RESULT_NOT_FOUND, "This phone doesn't let apps open Device details");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (opened && covered) {
            finish();
        } else if (asking) {
            // A moment later, because Android may still be opening its question.
            main.postDelayed(this::ask, 300);
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override
    protected void onStop() {
        covered = opened;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        PictureService.cancel(job);
        super.onDestroy();
    }

    private void end(int result, String words) {
        Toast.makeText(getApplicationContext(), words, Toast.LENGTH_LONG).show();
        setResult(result);
        finish();
    }
}
