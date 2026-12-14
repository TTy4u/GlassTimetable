package com.glasstimetable.app;

import android.content.Context;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Canonical weekly timetable. Calendar.DAY_OF_WEEK is one-based (Sunday == 1),
 * while Java arrays are zero-based; all indexing goes through calendarIndex(). */
public final class ScheduleData {
    private ScheduleData() {}

    public static final String[] DAYS = {
            "Воскресенье", "Понедельник", "Вторник", "Среда",
            "Четверг", "Пятница", "Суббота"
    };
    public static final String[] SHORT_DAYS = {"ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ"};

    public static final int FIRST_LESSON_START = 9 * 60 + 25;
    public static final int LESSON_DURATION_MINUTES = 40;
    public static final int BREAK_DURATION_MINUTES = 15;
    public static final int LESSON_INTERVAL_MINUTES = LESSON_DURATION_MINUTES + BREAK_DURATION_MINUTES;

    // Index 0 is Sunday, 1 Monday, ... 6 Saturday.
    // The lists below are for the user's first group only.
    private static final String[][] SUBJECTS = {
            {},
            {"История", "Русский язык", "Обзор", "Физика", "Химия"},
            {"Русский язык", "Английский", "История", "Литература", "Геометрия"},
            {"Русский язык", "Физика", "Литература", "География", "Алгебра"},
            {"Алгебра", "География", "Информатика · 1 группа", "Химия", "Биология"},
            {"Информатика · 1 группа", "Алгебра", "Английский · 1 группа", "Геометрия", "Статистика", "Общество"},
            {"Физика", "Биология", "Английский · 1 группа"}
    };

    private static int calendarIndex(int calendarDay) {
        return calendarDay - Calendar.SUNDAY;
    }

    public static String dayName(int calendarDay) {
        int index = calendarIndex(calendarDay);
        return index >= 0 && index < DAYS.length ? DAYS[index] : "";
    }

    public static String shortDayName(int calendarDay) {
        int index = calendarIndex(calendarDay);
        return index >= 0 && index < SHORT_DAYS.length ? SHORT_DAYS[index] : "";
    }

    public static String[] defaultSubjects(int calendarDay) {
        if (calendarDay < Calendar.SUNDAY || calendarDay > Calendar.SATURDAY) {
            return new String[0];
        }
        int index = calendarIndex(calendarDay);
        return SUBJECTS[index].clone();
    }

    public static class Lesson {
        public final int number;
        public final String subject;
        public final int start;
        public final int end;

        public Lesson(int number, String subject, int start, int end) {
            this.number = number;
            this.subject = subject;
            this.start = start;
            this.end = end;
        }

        public String time() {
            return format(start) + "–" + format(end);
        }
    }

    public static List<Lesson> lessons(int calendarDay) {
        return lessons(null, calendarDay);
    }

    public static List<Lesson> lessons(Context context, int calendarDay) {
        List<Lesson> result = new ArrayList<>();
        String[] defaults = defaultSubjects(calendarDay);
        if (defaults.length == 0) return result;

        // The preference key remains the Calendar day (2 = Monday, ...),
        // but the default array is indexed with calendarDay - SUNDAY.
        String[] day = context == null
                ? defaults
                : AppStore.getSubjects(context, calendarDay, defaults);

        int interval = context == null ? LESSON_INTERVAL_MINUTES
                : LESSON_DURATION_MINUTES + AppStore.breakMinutes(context);
        for (int i = 0; i < day.length; i++) {
            int lessonStart = FIRST_LESSON_START + i * interval;
            result.add(new Lesson(i + 1, day[i], lessonStart,
                    lessonStart + LESSON_DURATION_MINUTES));
        }
        return result;
    }

    public static String format(int minutes) {
        return String.format(Locale.getDefault(), "%02d:%02d", minutes / 60, minutes % 60);
    }

    public static int nowMinutes() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    public static String schoolSummary(int calendarDay) {
        List<Lesson> day = lessons(calendarDay);
        if (day.isEmpty()) return "Выходной";
        Lesson last = day.get(day.size() - 1);
        return day.size() + " уроков · до " + format(last.end);
    }
}
