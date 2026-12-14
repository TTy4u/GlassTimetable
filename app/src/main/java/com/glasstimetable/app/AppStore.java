package com.glasstimetable.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class AppStore {
    private static final String PREFS = "glass_timetable_data";
    private static final String TASKS = "homework_json";
    private static final String EXCEPTIONS = "training_exceptions";
    private static final String SUBJECT_OVERRIDES = "subject_overrides";
    private static final String SCHOOL_MODE = "school_mode";
    private static final String SCHEDULE_VERSION = "schedule_data_version";
    private static final int CURRENT_SCHEDULE_VERSION = 2;
    private AppStore() {}
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public static int breakMinutes(Context context) {
        return prefs(context).getInt("break_minutes", ScheduleData.BREAK_DURATION_MINUTES);
    }

    public static void setBreakMinutes(Context context, int minutes) {
        if (minutes < 1 || minutes > 60) throw new IllegalArgumentException("break_minutes");
        prefs(context).edit().putInt("break_minutes", minutes).apply();
    }

    public static class Homework {
        public String id, subject, description;
        public long dueAt;
        public boolean done;
        public Homework(String id, String subject, String description, long dueAt, boolean done) {
            this.id=id; this.subject=subject; this.description=description; this.dueAt=dueAt; this.done=done;
        }
    }

    public static List<Homework> getHomework(Context c) {
        List<Homework> items = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(TASKS, "[]"));
            for (int i=0;i<a.length();i++) {
                JSONObject o=a.getJSONObject(i);
                items.add(new Homework(o.optString("id"), o.optString("subject"), o.optString("description"), o.optLong("dueAt"), o.optBoolean("done")));
            }
        } catch (Exception ignored) {}
        return items;
    }
    public static void saveHomework(Context c, List<Homework> items) {
        JSONArray a = new JSONArray();
        try { for (Homework h:items) { JSONObject o=new JSONObject(); o.put("id",h.id); o.put("subject",h.subject); o.put("description",h.description); o.put("dueAt",h.dueAt); o.put("done",h.done); a.put(o); } } catch(Exception ignored) {}
        prefs(c).edit().putString(TASKS,a.toString()).apply();
    }
    public static void addHomework(Context c, Homework h) { List<Homework> a=getHomework(c); a.add(h); saveHomework(c,a); }
    public static void toggleHomework(Context c, String id) { List<Homework> a=getHomework(c); for(Homework h:a) if(h.id.equals(id)) h.done=!h.done; saveHomework(c,a); }
    public static void deleteHomework(Context c, String id) { List<Homework> a=getHomework(c); for(int i=a.size()-1;i>=0;i--) if(a.get(i).id.equals(id)) a.remove(i); saveHomework(c,a); }


    /**
     * v1 passed Calendar.DAY_OF_WEEK directly into a zero-based array. That shifted
     * every weekday by one. Clear only those legacy subject overrides once; homework
     * and date-specific school/training exceptions are preserved.
     */
    public static void ensureCanonicalSchedule(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getInt(SCHEDULE_VERSION, 0) < CURRENT_SCHEDULE_VERSION) {
            p.edit()
                    .remove(SUBJECT_OVERRIDES)
                    .putInt(SCHEDULE_VERSION, CURRENT_SCHEDULE_VERSION)
                    .apply();
        }
    }

    public static void resetSubjectsForDay(Context c, int calendarDay) {
        try {
            JSONObject all = new JSONObject(prefs(c).getString(SUBJECT_OVERRIDES, "{}"));
            all.remove(String.valueOf(calendarDay));
            prefs(c).edit().putString(SUBJECT_OVERRIDES, all.toString()).apply();
        } catch (Exception ignored) {
            prefs(c).edit().remove(SUBJECT_OVERRIDES).apply();
        }
    }

    public static String[] getSubjects(Context c, int day, String[] defaults) {
        try {
            JSONObject all=new JSONObject(prefs(c).getString(SUBJECT_OVERRIDES, "{}"));
            JSONArray a=all.optJSONArray(String.valueOf(day));
            if(a==null || a.length()!=defaults.length) return defaults;
            String[] out=new String[defaults.length];
            for(int i=0;i<out.length;i++) out[i]=a.optString(i,defaults[i]);
            return out;
        } catch(Exception e) { return defaults; }
    }
    public static void setSubject(Context c, int day, int index, String value, String[] defaults) {
        try {
            JSONObject all=new JSONObject(prefs(c).getString(SUBJECT_OVERRIDES, "{}"));
            JSONArray a=all.optJSONArray(String.valueOf(day));
            if(a==null || a.length()!=defaults.length) { a=new JSONArray(); for(String v:defaults) a.put(v); }
            a.put(index,value); all.put(String.valueOf(day),a);
            prefs(c).edit().putString(SUBJECT_OVERRIDES,all.toString()).apply();
        } catch(Exception ignored) {}
    }

    private static JSONObject exceptionMap(Context c) {
        try { return new JSONObject(prefs(c).getString(EXCEPTIONS, "{}")); } catch(Exception e) { return new JSONObject(); }
    }
    private static String key(Date date) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date); }

    public static boolean isSchoolOn(Context c, Date date) {
        java.util.Calendar cal=java.util.Calendar.getInstance(); cal.setTime(date);
        int d=cal.get(java.util.Calendar.DAY_OF_WEEK);
        boolean base=d>=java.util.Calendar.MONDAY && d<=java.util.Calendar.SATURDAY;
        JSONObject item=exceptionMap(c).optJSONObject(key(date));
        return item!=null && item.has("school") ? item.optBoolean("school",base) : base;
    }

    public static String getDayModeLabel(Context c, Date date) {
        JSONObject item=exceptionMap(c).optJSONObject(key(date));
        return item==null ? "" : item.optString("modeLabel", "");
    }

    // Presets are date-scoped. Applying one replaces previous exceptions for that date only.
    public static void setDayMode(Context c, Date date, String mode) {
        setDayModeRange(c, date, date, mode);
    }

    public static void setDayModeRange(Context c, Date from, Date to, String mode) {
        JSONObject all = exceptionMap(c);
        java.util.Calendar cursor = java.util.Calendar.getInstance();
        cursor.setTime(from);
        while (!cursor.getTime().after(to)) {
            applyMode(all, cursor.getTime(), mode);
            cursor.add(java.util.Calendar.DATE, 1);
        }
        prefs(c).edit().putString(EXCEPTIONS, all.toString()).apply();
    }

    private static void applyMode(JSONObject all, Date date, String mode) {
        String k=key(date);
        if ("normal".equals(mode)) {
            all.remove(k);
        } else {
            JSONObject item=new JSONObject();
            try {
                if ("sick".equals(mode)) {
                    item.put("school", false); item.put("morning", false); item.put("evening", false);
                    item.put("modeLabel", "Болею · школа и тренировки отменены");
                } else if ("holiday".equals(mode)) {
                    item.put("school", false);
                    item.put("modeLabel", "Каникулы · тренировки по обычному графику");
                } else if ("no_school".equals(mode)) {
                    item.put("school", false);
                    item.put("modeLabel", "Сегодня без школы");
                } else if ("no_training".equals(mode)) {
                    item.put("morning", false); item.put("evening", false);
                    item.put("modeLabel", "Сегодня без тренировок");
                } else if ("full_break".equals(mode)) {
                    item.put("school", false); item.put("morning", false); item.put("evening", false);
                    item.put("modeLabel", "Выходной · школа и тренировки отменены");
                } else if ("morning_off".equals(mode)) {
                    item.put("morning", false);
                    item.put("modeLabel", "Без утренней тренировки");
                } else if ("evening_off".equals(mode)) {
                    item.put("evening", false);
                    item.put("modeLabel", "Без вечерней тренировки");
                }
                all.put(k,item);
            } catch(Exception ignored) {}
        }
    }

    public static boolean isTrainingOn(Context c, Date date, boolean morning) {
        java.util.Calendar cal=java.util.Calendar.getInstance(); cal.setTime(date);
        int d=cal.get(java.util.Calendar.DAY_OF_WEEK);
        boolean base = morning ? (d>=java.util.Calendar.MONDAY && d<=java.util.Calendar.SATURDAY)
                : (d==java.util.Calendar.MONDAY || d==java.util.Calendar.TUESDAY || d==java.util.Calendar.THURSDAY || d==java.util.Calendar.FRIDAY);
        JSONObject all=exceptionMap(c); JSONObject item=all.optJSONObject(key(date));
        if(item==null) return base;
        String field=morning?"morning":"evening";
        return item.has(field) ? item.optBoolean(field,base) : base;
    }
    public static void setTrainingOn(Context c, Date date, boolean morning, boolean enabled) {
        JSONObject all=exceptionMap(c); String k=key(date); JSONObject item=all.optJSONObject(k);
        if(item==null) item=new JSONObject();
        try { item.put(morning?"morning":"evening",enabled); all.put(k,item); } catch(Exception ignored) {}
        prefs(c).edit().putString(EXCEPTIONS,all.toString()).apply();
    }
    public static void resetTrainingDate(Context c, Date date) {
        JSONObject all=exceptionMap(c); all.remove(key(date)); prefs(c).edit().putString(EXCEPTIONS,all.toString()).apply();
    }
}
