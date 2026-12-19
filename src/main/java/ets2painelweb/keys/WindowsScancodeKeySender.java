package ets2painelweb.keys;

import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import ets2painelweb.telemetry.RunningGameDetector;

public final class WindowsScancodeKeySender implements KeySender {

    private static final int KEYEVENTF_KEYUP = 0x0002;
    private static final int KEYEVENTF_SCANCODE = 0x0008;

    private final Object oneKeyAtATime = new Object();
    @Override public void change(int scan, boolean down) { sendScancodeEvent(scan, down ? 0 : KEYEVENTF_KEYUP); }

    @Override
    public void pressAndRelease(int scancode, int holdMs, int pauseAfterReleaseMs) {
        synchronized (oneKeyAtATime) {
            sendScancodeEvent(scancode, KEYEVENTF_SCANCODE);
            sleepMs(holdMs);
            sendScancodeEvent(scancode, KEYEVENTF_SCANCODE | KEYEVENTF_KEYUP);
            sleepMs(pauseAfterReleaseMs);
        }
    }

    private static void sendScancodeEvent(int scancode, int flags) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        input.input.setType("ki");
        input.input.ki.wVk = new WinDef.WORD(0);
        input.input.ki.wScan = new WinDef.WORD(scancode);
        input.input.ki.dwFlags = new WinDef.DWORD(flags);
        input.input.ki.time = new WinDef.DWORD(0);
        input.input.ki.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        WinUser.INPUT[] inputs = (WinUser.INPUT[]) input.toArray(1);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1), inputs, input.size());
    }

    @Override
    public String foregroundProcessNameLowercaseWithoutExe() {
        try {
            WinDef.HWND window = User32.INSTANCE.GetForegroundWindow();
            if (window == null) return null;
            IntByReference processId = new IntByReference();
            User32.INSTANCE.GetWindowThreadProcessId(window, processId);
            return ProcessHandle.of(processId.getValue())
                    .map(RunningGameDetector::executableNameLowercaseWithoutExe).orElse(null);
        } catch (RuntimeException | Error e) {
            return null;
        }
    }

    private static void sleepMs(int ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
