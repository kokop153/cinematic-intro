package com.guotengyu.intro;

public final class IntroLock {
    private static boolean locked;

    private IntroLock() {
    }

    public static void lock() {
        locked = true;
    }

    public static void unlock() {
        locked = false;
    }

    public static boolean isLocked() {
        return locked;
    }
}
