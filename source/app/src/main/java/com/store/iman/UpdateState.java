package com.store.iman;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * حالة تحديث واحدة مشتركة في الـprocess: الـ{@link UpdateService} بيكتب فيها،
 * والديالوج بيقرا منها ويسمع التغييرات.
 *
 * الفايدة: لو المستخدم قفل الديالوج أو خرج من التطبيق ورجع، الشاشة بتلاقي نفس
 * النسبة اللي السيرفس واصلها — مش بتبدأ من الصفر.
 */
public class UpdateState {

    public static final int IDLE = 0;
    public static final int DOWNLOADING = 1;
    public static final int APPLYING = 2;
    public static final int READY = 3;
    public static final int FAILED = 4;

    /** بيتنادى من أي thread؛ اللي عايز يحدّث واجهة لازم ينقل نفسه للـmain. */
    public interface Listener {
        void onUpdate(int stage, int percent, String message);
    }

    private static final CopyOnWriteArrayList<Listener> listeners =
            new CopyOnWriteArrayList<Listener>();

    private static volatile int stage = IDLE;
    private static volatile int percent = 0;
    private static volatile String message = "";

    public static int stage() {
        return stage;
    }

    public static int percent() {
        return percent;
    }

    public static String message() {
        return message;
    }

    /** فيه شغل شغال دلوقتي (تنزيل أو تطبيق باتش)؟ */
    public static boolean running() {
        return stage == DOWNLOADING || stage == APPLYING;
    }

    public static void set(int newStage, int newPercent, String newMessage) {
        stage = newStage;
        percent = Math.max(0, Math.min(100, newPercent));
        message = newMessage == null ? "" : newMessage;
        for (Listener l : listeners) {
            try {
                l.onUpdate(stage, percent, message);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public static void removeListener(Listener l) {
        if (l != null) listeners.remove(l);
    }

    /** للاختبارات: نرجّع الحالة لأولها. */
    static void reset() {
        listeners.clear();
        set(IDLE, 0, "");
    }
}
