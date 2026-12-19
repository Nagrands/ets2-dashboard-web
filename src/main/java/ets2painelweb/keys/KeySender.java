package ets2painelweb.keys;

public interface KeySender {
    default void change(int scan, boolean down) { throw new UnsupportedOperationException(); }

    void pressAndRelease(int scancode, int holdMs, int pauseAfterReleaseMs);

    String foregroundProcessNameLowercaseWithoutExe();
}
