package com.glasstimetable.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Responsive charcoal-glass timetable widget. */
public class ScheduleWidgetProvider extends AppWidgetProvider {
    private static final String ACTION_REFRESH = "com.glasstimetable.app.REFRESH_WIDGETS";
    private static final int WIDE_MIN_WIDTH_DP = 280;
    private static final int WIDE_MIN_HEIGHT_DP = 150;
    private static final String TAG = "GlassTimetableWidget";

    private static final int[] ROW_IDS = {
            R.id.widget_lesson_row_1, R.id.widget_lesson_row_2,
            R.id.widget_lesson_row_3, R.id.widget_lesson_row_4,
            R.id.widget_lesson_row_5, R.id.widget_lesson_row_6
    };
    private static final int[] TIME_IDS = {
            R.id.widget_lesson_time_1, R.id.widget_lesson_time_2,
            R.id.widget_lesson_time_3, R.id.widget_lesson_time_4,
            R.id.widget_lesson_time_5, R.id.widget_lesson_time_6
    };
    private static final int[] SUBJECT_IDS = {
            R.id.widget_lesson_subject_1, R.id.widget_lesson_subject_2,
            R.id.widget_lesson_subject_3, R.id.widget_lesson_subject_4,
            R.id.widget_lesson_subject_5, R.id.widget_lesson_subject_6
    };

    private static final class WidgetState {
        String status = "РАСПИСАНИЕ";
        String title = "Свободный день";
        String detail = "Сегодня нет уроков";
        String next = "ДАЛЬШЕ · Отдых";
        String countdownPrefix = "";
        long countdownSeconds = 0;
        int focusLessonNumber = -1;
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateOne(context, manager, id);
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                                     int appWidgetId, Bundle newOptions) {
        updateOne(context, manager, appWidgetId);
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            refreshAll(context);
        }
    }

    public static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidgetProvider.class));
        for (int id : ids) updateOne(context, manager, id);
    }

    static RemoteViews forHost(Context context, Calendar now, Bundle options, int id) {
        // Let Android select the best fitting layout for the actual host size.
        // The MIN_WIDTH and MIN_HEIGHT extras can describe different rotations.
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            java.util.Map<android.util.SizeF, RemoteViews> sizes = new java.util.LinkedHashMap<>();
            sizes.put(new android.util.SizeF(110, 56), render(context, now, false, id));
            sizes.put(new android.util.SizeF(WIDE_MIN_WIDTH_DP, WIDE_MIN_HEIGHT_DP),
                    render(context, now, true, id));
            return new RemoteViews(sizes);
        }
        boolean portrait = context.getResources().getConfiguration().orientation
                != android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int width = options.getInt(portrait ? AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
                : AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int height = options.getInt(portrait ? AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                : AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        return render(context, now, width >= WIDE_MIN_WIDTH_DP && height >= WIDE_MIN_HEIGHT_DP, id);
    }

    private static void updateOne(Context context, AppWidgetManager manager, int id) {
        try {
            updateOneInternal(context, manager, id);
        } catch (RuntimeException error) {
            android.util.Log.e(TAG, "Full widget update failed; using initial layout", error);
            try {
                RemoteViews fallback = new RemoteViews(context.getPackageName(), R.layout.widget_initial);
                fallback.setTextViewText(R.id.widget_root, context.getString(R.string.widget_retry));
                Intent open = new Intent(context, MainActivity.class);
                PendingIntent click = PendingIntent.getActivity(context, id, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                fallback.setOnClickPendingIntent(R.id.widget_root, click);
                manager.updateAppWidget(id, fallback);
            } catch (RuntimeException fallbackError) {
                android.util.Log.e(TAG, "Widget fallback also failed", fallbackError);
            }
        }
    }

    private static void updateOneInternal(Context context, AppWidgetManager manager, int id) {
        Calendar now = Calendar.getInstance();
        RemoteViews views = forHost(context, now, manager.getAppWidgetOptions(id), id);
        manager.updateAppWidget(id, views);
        try {
            scheduleNextBoundary(context, now);
        } catch (RuntimeException error) {
            android.util.Log.e(TAG, "Unable to schedule refresh", error);
        }
    }

    static RemoteViews render(Context context, Calendar now, boolean wide, int id) {
        AppStore.ensureCanonicalSchedule(context);
        int layout = wide ? R.layout.schedule_widget : R.layout.schedule_widget_compact;
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);

        Date date = now.getTime();
        int day = now.get(Calendar.DAY_OF_WEEK);
        int nowSeconds = now.get(Calendar.HOUR_OF_DAY) * 3600
                + now.get(Calendar.MINUTE) * 60 + now.get(Calendar.SECOND);
        Locale russian = new Locale("ru", "RU");
        String dateText = new SimpleDateFormat("EEE, d MMM", russian)
                .format(date);
        views.setTextViewText(R.id.widget_header_label, "Расписание");
        views.setTextViewText(R.id.widget_day, dateText);

        boolean schoolOn = AppStore.isSchoolOn(context, date);
        List<ScheduleData.Lesson> lessons = schoolOn
                ? ScheduleData.lessons(context, day)
                : Collections.<ScheduleData.Lesson>emptyList();
        WidgetState state = buildState(context, date, day, nowSeconds, lessons);

        views.setTextViewText(R.id.widget_status_label, state.status);
        String title = state.title;
        if (!wide && title.endsWith(" тренировка")) title = "Тренировка";
        views.setTextViewText(R.id.widget_title, title);
        views.setTextViewText(R.id.widget_subtitle, state.detail);
        views.setTextViewText(R.id.widget_next, wide ? state.next : state.next.replace("Отдых и восстановление", "Отдых"));

        if (state.countdownSeconds > 0) {
            long base = SystemClock.elapsedRealtime() + state.countdownSeconds * 1000L
                    - now.get(Calendar.MILLISECOND);
            views.setViewVisibility(R.id.widget_countdown, View.VISIBLE);
            views.setChronometer(R.id.widget_countdown, base,
                    wide ? state.countdownPrefix + " %s" : "%s", true);
            views.setChronometerCountDown(R.id.widget_countdown, true);
        } else {
            views.setViewVisibility(R.id.widget_countdown, View.GONE);
        }

        if (wide) updateLessonRows(views, lessons, state.focusLessonNumber);

        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(context, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pending);
        return views;
    }

    private static PendingIntent refreshIntent(Context context, int flags) {
        Intent intent = new Intent(context, ScheduleWidgetProvider.class).setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(context, 7129, intent, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override public void onDisabled(Context context) {
        PendingIntent pending = refreshIntent(context, PendingIntent.FLAG_NO_CREATE);
        if (pending != null) {
            context.getSystemService(AlarmManager.class).cancel(pending);
            pending.cancel();
        }
    }

    /** Schedule one lightweight refresh at the next timetable transition. The
     * Chronometer itself counts smoothly; this refresh swaps the title/status
     * when a workout or lesson actually starts or ends. */
    private static void scheduleNextBoundary(Context context, Calendar now) {
        Date date = now.getTime();
        int day = now.get(Calendar.DAY_OF_WEEK);
        int minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int next = 24 * 60;
        if (AppStore.isTrainingOn(context, date, true)) {
            if (minutes < 7 * 60) next = 7 * 60;
            else if (minutes < 9 * 60) next = 9 * 60;
        }
        if (AppStore.isSchoolOn(context, date)) {
            for (ScheduleData.Lesson lesson : ScheduleData.lessons(context, day)) {
                if (minutes < lesson.start) next = Math.min(next, lesson.start);
                if (minutes < lesson.end) next = Math.min(next, lesson.end);
            }
        }
        if (AppStore.isTrainingOn(context, date, false)) {
            int start = day == Calendar.FRIDAY ? 15 * 60 : 14 * 60;
            if (minutes < start) next = Math.min(next, start);
            else if (minutes < start + 180) next = Math.min(next, start + 180);
        }
        Calendar trigger = (Calendar) now.clone();
        if (next == 1440) trigger.add(Calendar.DATE, 1);
        trigger.set(Calendar.HOUR_OF_DAY, next / 60 % 24);
        trigger.set(Calendar.MINUTE, next % 60);
        trigger.set(Calendar.SECOND, 0);
        trigger.set(Calendar.MILLISECOND, 0);
        context.getSystemService(AlarmManager.class).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, trigger.getTimeInMillis(),
                refreshIntent(context, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static WidgetState buildState(Context context, Date date, int day,
                                          int nowSeconds,
                                          List<ScheduleData.Lesson> lessons) {
        WidgetState state = new WidgetState();
        boolean morningOn = AppStore.isTrainingOn(context, date, true);
        boolean eveningOn = AppStore.isTrainingOn(context, date, false);
        int eveningStart = day == Calendar.FRIDAY ? 15 * 60 : 14 * 60;
        int eveningEnd = day == Calendar.FRIDAY ? 18 * 60 : 17 * 60;

        if (day == Calendar.SUNDAY && !morningOn && !eveningOn) {
            state.status = "ВОСКРЕСЕНЬЕ";
            state.title = "День отдыха";
            state.detail = "Без школы и тренировок";
            state.next = "ДАЛЬШЕ · Новый учебный день";
            return state;
        }

        // The morning training is the first event of every school day; it must
        // appear before the first lesson in both the widget and the app screen.
        if (morningOn && nowSeconds < 7 * 3600) {
            state.status = "ДАЛЬШЕ · УТРЕННЯЯ ТРЕНИРОВКА";
            state.title = "Тренировка";
            state.detail = "07:00–09:00";
            state.countdownSeconds = 7 * 3600L - nowSeconds;
            state.countdownPrefix = "Через";
            state.next = lessons.isEmpty() ? (eveningOn ? "ДАЛЬШЕ · Тренировка · " + ScheduleData.format(eveningStart) : "ДАЛЬШЕ · Свободное время")
                    : "ДАЛЬШЕ · Школа · " + ScheduleData.format(lessons.get(0).start);
            return state;
        }

        if (morningOn && nowSeconds >= 7 * 3600 && nowSeconds < 9 * 3600) {
            state.status = "СЕЙЧАС · ТРЕНИРОВКА";
            state.title = "Утренняя тренировка";
            state.detail = "07:00–09:00";
            state.countdownSeconds = 9 * 3600L - nowSeconds;
            state.countdownPrefix = "До конца";
            state.next = lessons.isEmpty() ? (eveningOn ? "ДАЛЬШЕ · Тренировка · " + ScheduleData.format(eveningStart) : "ДАЛЬШЕ · Отдых") : "ДАЛЬШЕ · Школа · 09:25";
            return state;
        }

        ScheduleData.Lesson current = null;
        ScheduleData.Lesson upcoming = null;
        ScheduleData.Lesson afterUpcoming = null;
        for (ScheduleData.Lesson lesson : lessons) {
            if (nowSeconds >= lesson.start * 60L && nowSeconds < lesson.end * 60L) {
                current = lesson;
            }
            if (lesson.start * 60L > nowSeconds) {
                if (upcoming == null) upcoming = lesson;
                else if (afterUpcoming == null) afterUpcoming = lesson;
            }
        }

        if (current != null) {
            state.status = "СЕЙЧАС · УРОК " + current.number;
            state.title = widgetSubject(current.subject);
            state.detail = "Урок " + current.number + " · " + current.time();
            state.countdownSeconds = current.end * 60L - nowSeconds;
            state.countdownPrefix = "До звонка";
            state.focusLessonNumber = current.number;
            if (upcoming != null) {
                state.next = "ДАЛЬШЕ · " + widgetSubject(upcoming.subject)
                        + " · " + ScheduleData.format(upcoming.start);
            } else {
                state.next = eveningOn ? "ДАЛЬШЕ · Тренировка · " + ScheduleData.format(eveningStart)
                        : "ДАЛЬШЕ · Домашние задания";
            }
            return state;
        }

        if (upcoming != null) {
            state.status = "СЛЕДУЮЩИЙ УРОК · №" + upcoming.number;
            state.title = widgetSubject(upcoming.subject);
            state.detail = "Урок " + upcoming.number + " · " + upcoming.time();
            state.countdownSeconds = upcoming.start * 60L - nowSeconds;
            state.countdownPrefix = "Через";
            state.focusLessonNumber = upcoming.number;
            if (afterUpcoming != null) {
                state.next = "ДАЛЬШЕ · " + widgetSubject(afterUpcoming.subject)
                        + " · " + ScheduleData.format(afterUpcoming.start);
            } else {
                state.next = eveningOn ? "ПОСЛЕ · Тренировка · " + ScheduleData.format(eveningStart)
                        : "ПОСЛЕ · Свободное время";
            }
            return state;
        }

        if (eveningOn && nowSeconds >= eveningStart * 60L && nowSeconds < eveningEnd * 60L) {
            state.status = "СЕЙЧАС · ТРЕНИРОВКА";
            state.title = "Вечерняя тренировка";
            state.detail = ScheduleData.format(eveningStart) + "–" + ScheduleData.format(eveningEnd);
            state.countdownSeconds = eveningEnd * 60L - nowSeconds;
            state.countdownPrefix = "До конца";
            state.next = "ДАЛЬШЕ · Отдых и восстановление";
            return state;
        }

        if (eveningOn && nowSeconds < eveningStart * 60L) {
            state.status = lessons.isEmpty() ? "ДАЛЬШЕ · ТРЕНИРОВКА" : "ПОСЛЕ УРОКОВ";
            state.title = "Вечерняя тренировка";
            state.detail = ScheduleData.format(eveningStart) + "–" + ScheduleData.format(eveningEnd);
            state.countdownSeconds = eveningStart * 60L - nowSeconds;
            state.countdownPrefix = "До тренировки";
            state.next = "ПОСЛЕ · Отдых";
            return state;
        }

        state.status = lessons.isEmpty() ? "СВОБОДНЫЙ ДЕНЬ" : "УРОКИ ЗАКОНЧИЛИСЬ";
        state.title = lessons.isEmpty() ? "Свободный день" : "Свободное время";
        state.detail = AppStore.getDayModeLabel(context, date);
        if (state.detail == null || state.detail.isEmpty()) {
            state.detail = lessons.isEmpty() ? "Сегодня нет школьных занятий"
                    : "Школьная часть дня завершена";
        }
        state.next = "ДАЛЬШЕ · Домашние задания / отдых";
        return state;
    }

    private static String widgetSubject(String subject) {
        if (subject == null) return "";
        return subject.replace(" · 1 группа", "");
    }

    private static void updateLessonRows(RemoteViews views, List<ScheduleData.Lesson> lessons,
                                         int focusLessonNumber) {
        for (int i = 0; i < ROW_IDS.length; i++) {
            if (i < lessons.size()) {
                ScheduleData.Lesson lesson = lessons.get(i);
                boolean focus = lesson.number == focusLessonNumber;
                views.setViewVisibility(ROW_IDS[i], View.VISIBLE);
                views.setTextViewText(TIME_IDS[i], ScheduleData.format(lesson.start));
                views.setTextViewText(SUBJECT_IDS[i], widgetSubject(lesson.subject));
                views.setTextColor(TIME_IDS[i], focus ? 0xFF39CD72 : 0xFF969A9E);
                views.setTextColor(SUBJECT_IDS[i], focus ? 0xFFFFFFFF : 0xFFECEDEE);
                views.setInt(ROW_IDS[i], "setBackgroundResource",
                        focus ? R.drawable.widget_row_active : R.drawable.widget_row_default);
            } else {
                views.setViewVisibility(ROW_IDS[i], View.GONE);
            }
        }
    }
}
