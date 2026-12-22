package rikka.shizuku.server;

import android.app.Application;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.io.*;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {24, 25}, application = Application.class)
public class UserServiceProcessCompatibilityTest {
    static class LegacyProcess extends Process {
        boolean exited;
        boolean destroyed;
        boolean forced;
        boolean timedWait;
        @Override public OutputStream getOutputStream() { return new ByteArrayOutputStream(); }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(new byte[0]); }
        @Override public InputStream getErrorStream() { return new ByteArrayInputStream(new byte[0]); }
        @Override public int waitFor() { throw new AssertionError("Unbounded wait"); }
        @Override public boolean waitFor(long timeout, TimeUnit unit) {
            timedWait = true;
            if (android.os.Build.VERSION.SDK_INT < 26) throw new AssertionError("API 26 waitFor");
            return exited;
        }
        @Override public int exitValue() {
            if (!exited) throw new IllegalThreadStateException();
            return 0;
        }
        @Override public void destroy() { destroyed = true; }
        @Override public Process destroyForcibly() {
            if (android.os.Build.VERSION.SDK_INT < 26) throw new AssertionError("API 26 destroyForcibly");
            forced = true;
            return this;
        }
    }

    @Test public void completedProcessIsObservedWithoutNewApis() throws Exception {
        LegacyProcess process = new LegacyProcess();
        process.exited = true;
        assertTrue(UserServiceManager.waitForProcess(process, 10, TimeUnit.SECONDS));
        assertFalse(process.timedWait);
    }

    @Test public void hungShellTimesOutAndCanBeDestroyedOnAndroid7() throws Exception {
        LegacyProcess process = new LegacyProcess();
        long start = System.nanoTime();
        assertFalse(UserServiceManager.waitForProcess(process, 20, TimeUnit.MILLISECONDS));
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 1000);
        UserServiceManager.destroyProcess(process);
        assertTrue(process.destroyed);
        assertFalse(process.forced);
    }

    @Test public void oldWaitHonorsThreadInterruption() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class,
                    () -> UserServiceManager.waitForProcess(new LegacyProcess(), 15, TimeUnit.SECONDS));
        } finally { Thread.interrupted(); }
    }

    @Config(sdk = {26, 34})
    @Test public void modernAndroidRetainsTimedWaitAndForcedCleanup() throws Exception {
        LegacyProcess process = new LegacyProcess();
        process.exited = true;
        assertTrue(UserServiceManager.waitForProcess(process, 15, TimeUnit.SECONDS));
        UserServiceManager.destroyProcess(process);
        assertTrue(process.timedWait);
        assertTrue(process.forced);
    }
}
