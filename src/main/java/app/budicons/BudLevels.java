package app.budicons;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * The battery of the left bud, the right bud and the case, as the earbuds themselves tell it. Two
 * ways of asking are known here. Both only read: nothing in the earbuds is changed.
 */
final class BudLevels {
    static final int LEFT = 0;
    static final int RIGHT = 1;
    static final int CASE = 2;
    static final int NONE = -1;

    /** In percent, or NONE for a part that didn't say. In the order left, right, case. */
    final int[] percent = {NONE, NONE, NONE};
    final boolean[] charging = new boolean[3];

    boolean any() {
        return percent[LEFT] != NONE || percent[RIGHT] != NONE || percent[CASE] != NONE;
    }

    @Override
    public String toString() {
        return Arrays.toString(percent) + Arrays.toString(charging);
    }

    /** Bit 7 says that the part is charging, the other seven are the level. */
    private void set(int part, int raw) {
        int level = raw & 0x7F;
        // A part that is switched off reports 0, which isn't a level worth showing.
        if (part >= LEFT && part <= CASE && level > 0 && level <= 100) {
            percent[part] = level;
            charging[part] = (raw & 0x80) != 0;
        }
    }

    /**
     * The language of OPPO, OnePlus and realme earbuds. A message is AA, the length of the rest,
     * two zeros, a command (low byte first), a running number, the length of the data (low byte
     * first) and the data. An answer has the command's top bit set.
     */
    static final class Oppo {
        static final int HELLO = 0x0100;
        static final int BATTERY = 0x0106;
        private static final int ANSWER = 0x8000;
        private static final int EVENT = 0x0204;
        private static final int BATTERY_EVENT = 1;
        private static final int LONGEST = 4096;

        private Oppo() {}

        static BudLevels ask(InputStream in, OutputStream out) throws IOException {
            out.write(message(HELLO, 1));
            out.write(message(BATTERY, 2));
            out.flush();
            while (true) {
                BudLevels levels = levels(next(in));
                if (levels != null && levels.any()) {
                    return levels;
                }
            }
        }

        static byte[] message(int command, int number) {
            return new byte[] {(byte) 0xAA, 7, 0, 0,
                (byte) command, (byte) (command >> 8), (byte) number, 0, 0};
        }

        /** The next message without its AA and length. */
        private static byte[] next(InputStream in) throws IOException {
            while (true) {
                int value = one(in);
                if (value != 0xAA) {
                    continue;
                }
                int length = 0;
                int shift = 0;
                int part;
                do {
                    part = one(in);
                    length |= (part & 0x7F) << shift;
                    shift += 7;
                } while ((part & 0x80) != 0 && shift < 21);
                if (length >= 7 && length <= LONGEST) {
                    return exactly(in, length);
                }
            }
        }

        /** Null when the message isn't about the battery. */
        static BudLevels levels(byte[] message) {
            if (message.length < 9) {
                return null;
            }
            int command = message[2] & 0xFF | (message[3] & 0xFF) << 8;
            int length = message[5] & 0xFF | (message[6] & 0xFF) << 8;
            int first = message[7] & 0xFF;
            boolean fits = length >= 2 && 7 + length <= message.length;
            boolean answer = command == (BATTERY | ANSWER) && first == 0;
            boolean event = command == EVENT && first == BATTERY_EVENT;
            if (!fits || !answer && !event) {
                return null;
            }
            BudLevels levels = new BudLevels();
            int count = message[8] & 0xFF;
            for (int i = 0; i < count && 9 + 2 * i + 1 < 7 + length; i++) {
                levels.set((message[9 + 2 * i] & 0xFF) - 1, message[10 + 2 * i] & 0xFF);
            }
            return levels;
        }
    }

    /**
     * Google's public Fast Pair message stream. Earbuds with it tell their battery as soon as
     * something connects, so there is nothing to ask. A message is a group, a code, the length of
     * the data (high byte first) and the data.
     */
    static final class FastPair {
        private static final int DEVICE = 3;
        private static final int BATTERY = 3;

        private FastPair() {}

        static BudLevels listen(InputStream in) throws IOException {
            while (true) {
                int group = one(in);
                int code = one(in);
                int length = one(in) << 8 | one(in);
                byte[] data = exactly(in, length);
                if (group == DEVICE && code == BATTERY && length >= 3) {
                    BudLevels levels = new BudLevels();
                    for (int part = LEFT; part <= CASE; part++) {
                        levels.set(part, data[part] & 0xFF);
                    }
                    if (levels.any()) {
                        return levels;
                    }
                }
            }
        }
    }

    private static int one(InputStream in) throws IOException {
        int value = in.read();
        if (value < 0) {
            throw new IOException("The earbuds closed the connection");
        }
        return value;
    }

    private static byte[] exactly(InputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        for (int at = 0; at < length;) {
            int read = in.read(data, at, length - at);
            if (read < 0) {
                throw new IOException("The earbuds closed the connection");
            }
            at += read;
        }
        return data;
    }
}
