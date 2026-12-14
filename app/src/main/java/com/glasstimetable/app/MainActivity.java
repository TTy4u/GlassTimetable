package com.glasstimetable.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    // Charcoal glass palette from the supplied widget reference: no blue gradients.
    private static final int BG = Color.rgb(10, 10, 11);
    private static final int CARD = Color.rgb(25, 26, 28);
    private static final int CARD_SOFT = Color.rgb(32, 33, 35);
    private static final int ROW = Color.rgb(20, 21, 23);
    private static final int ACTIVE = Color.rgb(32, 48, 37);
    private static final int TEXT = Color.rgb(245, 246, 246);
    private static final int MUTED = Color.rgb(151, 155, 159);
    private static final int ACCENT = Color.rgb(55, 205, 105);
    private static final int EDGE = Color.argb(24, 255, 255, 255);
    private LinearLayout root, content;
    private String page = "home";
    private Calendar selectedDate = Calendar.getInstance();
    private Calendar selectedEndDate = Calendar.getInstance();
    private int selectedDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
    private ScrollView scroll;
    private final android.os.Handler clock = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if ("home".equals(page)) {
                int y = scroll.getScrollY();
                showPage("home");
                ScrollView current = scroll;
                current.post(() -> current.scrollTo(0, y));
            }
            clock.postDelayed(this, 60000L - System.currentTimeMillis() % 60000L);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        tick.run();
    }

    @Override protected void onPause() {
        clock.removeCallbacks(tick);
        super.onPause();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        createNotificationChannel();
        AppStore.ensureCanonicalSchedule(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 42);
        }
        showPage("home");
        ScheduleWidgetProvider.refreshAll(this);
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private GradientDrawable rounded(int c, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(c);
        d.setCornerRadius(dp(16));
        if (stroke != Color.TRANSPARENT) d.setStroke(dp(1), stroke);
        return d;
    }
    private int blend(int base, int with, float ratio) {
        return Color.rgb((int)(Color.red(base)*(1-ratio)+Color.red(with)*ratio), (int)(Color.green(base)*(1-ratio)+Color.green(with)*ratio), (int)(Color.blue(base)*(1-ratio)+Color.blue(with)*ratio));
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextColor(color); t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL); return t;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v, int all) { v.setPadding(dp(all),dp(all),dp(all),dp(all)); }
    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h)); }
    private void gap(LinearLayout l, int h) { View v=new View(this); l.addView(v,lp(1,h)); }
    private TextView button(String title, Runnable run) {
        TextView b=text(title,14,TEXT,true); b.setGravity(Gravity.CENTER); b.setPadding(dp(14),dp(11),dp(14),dp(11));
        b.setBackground(rounded(CARD_SOFT, EDGE));
        b.setOnClickListener(v->run.run());
        return b;
    }
    private LinearLayout card() {
        LinearLayout c=column();
        c.setPadding(dp(16),dp(15),dp(16),dp(15));
        c.setBackground(rounded(CARD, EDGE));
        c.setElevation(0f);
        return c;
    }

    private void showPage(String next) {
        page=next;
        root=column(); root.setBackgroundColor(BG); root.setPadding(dp(14),dp(10),dp(14),dp(6));
        LinearLayout header=row();
        TextView brand=text("GLASS",18,TEXT,true); header.addView(brand);
        TextView sub=text("  /  TIMETABLE",10,ACCENT,true); header.addView(sub);
        View spacer=new View(this); header.addView(spacer,new LinearLayout.LayoutParams(0,dp(1),1));
        TextView date=text(new SimpleDateFormat("EEE, d MMM",new Locale("ru", "RU")).format(new Date()).toUpperCase(new Locale("ru", "RU")),11,MUTED,true); header.addView(date);
        root.addView(header,lp(-1,46));
        content=column(); scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.addView(content); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=row(); nav.setGravity(Gravity.CENTER); nav.setPadding(0,dp(8),0,dp(4));
        nav.addView(navButton("День","home"),new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(navButton("Неделя","schedule"),new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(navButton("Трен.","training"),new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(navButton("ДЗ","homework"),new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(navButton("Режим","modes"),new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(nav,lp(-1,60));
        setContentView(root);
        if("home".equals(page)) buildHome(); else if("schedule".equals(page)) buildSchedule(); else if("training".equals(page)) buildTraining(); else if("homework".equals(page)) buildHomework(); else buildModes();
    }
    private TextView navButton(String name,String target) {
        boolean selected=page.equals(target);
        TextView b=text(name,11,selected?ACCENT:MUTED,true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(2),dp(5),dp(2),dp(5));
        b.setBackground(rounded(selected?ACTIVE:BG, selected?Color.argb(70,55,205,105):Color.TRANSPARENT));
        b.setOnClickListener(v->showPage(target));
        return b;
    }
    private void heading(String title,String subtitle) {
        content.addView(text(title,24,TEXT,true),lp(-1,40));
        if(subtitle!=null) content.addView(text(subtitle,12,MUTED,false),lp(-1,26));
        gap(content,8);
    }

    private static final class HomeEvent {
        String headline;
        String title;
        String detail;
        String countdown;
        boolean upcomingLesson;
    }

    private HomeEvent resolveHomeEvent(int day, int nowSeconds) {
        HomeEvent event = new HomeEvent();
        Date today = new Date();
        boolean schoolOn = AppStore.isSchoolOn(this, today);
        boolean morningOn = AppStore.isTrainingOn(this, today, true);
        boolean eveningOn = AppStore.isTrainingOn(this, today, false);
        int eveningStart = day == Calendar.FRIDAY ? 15 * 60 : 14 * 60;
        int eveningEnd = day == Calendar.FRIDAY ? 18 * 60 : 17 * 60;
        List<ScheduleData.Lesson> lessons = schoolOn
                ? ScheduleData.lessons(this, day) : java.util.Collections.<ScheduleData.Lesson>emptyList();

        if (morningOn && nowSeconds < 7 * 3600) {
            event.headline = "ДАЛЬШЕ · УТРЕННЯЯ ТРЕНИРОВКА";
            event.title = "Тренировка";
            event.detail = "07:00–09:00";
            event.countdown = "До начала " + duration((7 * 3600 - nowSeconds + 59) / 60);
            return event;
        }
        if (morningOn && nowSeconds >= 7 * 3600 && nowSeconds < 9 * 3600) {
            event.headline = "СЕЙЧАС · УТРЕННЯЯ ТРЕНИРОВКА";
            event.title = "Тренировка";
            event.detail = "07:00–09:00";
            event.countdown = "До конца " + duration((9 * 3600 - nowSeconds + 59) / 60);
            return event;
        }

        for (ScheduleData.Lesson lesson : lessons) {
            if (nowSeconds >= lesson.start * 60L && nowSeconds < lesson.end * 60L) {
                event.headline = "СЕЙЧАС · УРОК №" + lesson.number;
                event.title = lesson.subject;
                event.detail = "Урок " + lesson.number + " · " + lesson.time();
                event.countdown = "До звонка " + duration((lesson.end * 60 - nowSeconds + 59) / 60);
                return event;
            }
        }
        for (ScheduleData.Lesson lesson : lessons) {
            if (nowSeconds < lesson.start * 60L) {
                event.upcomingLesson = true;
                event.headline = "СЛЕДУЮЩИЙ УРОК · №" + lesson.number;
                event.title = lesson.subject;
                event.detail = "Начало " + ScheduleData.format(lesson.start) + " · " + lesson.time();
                event.countdown = "До начала " + duration((lesson.start * 60 - nowSeconds + 59) / 60);
                return event;
            }
        }

        if (eveningOn && nowSeconds >= eveningStart * 60L && nowSeconds < eveningEnd * 60L) {
            event.headline = "СЕЙЧАС · ВЕЧЕРНЯЯ ТРЕНИРОВКА";
            event.title = "Тренировка";
            event.detail = ScheduleData.format(eveningStart) + "–" + ScheduleData.format(eveningEnd);
            event.countdown = "До конца " + duration((eveningEnd * 60 - nowSeconds + 59) / 60);
            return event;
        }
        if (eveningOn && nowSeconds < eveningStart * 60L) {
            event.headline = schoolOn && !lessons.isEmpty() ? "ПОСЛЕ УРОКОВ" : "ДАЛЬШЕ · ВЕЧЕРНЯЯ ТРЕНИРОВКА";
            event.title = "Вечерняя тренировка";
            event.detail = ScheduleData.format(eveningStart) + "–" + ScheduleData.format(eveningEnd);
            event.countdown = "До тренировки " + duration((eveningStart * 60 - nowSeconds + 59) / 60);
            return event;
        }

        if (day == Calendar.SUNDAY) {
            event.headline = "ВОСКРЕСЕНЬЕ · ВЫХОДНОЙ";
            event.title = "День отдыха";
            event.detail = "Без школы и тренировок";
            event.countdown = "Время для себя";
        } else if (!schoolOn && !morningOn && !eveningOn) {
            event.headline = "ШКОЛА И ТРЕНИРОВКИ ОТМЕНЕНЫ";
            event.title = "Свободный день";
            event.detail = AppStore.getDayModeLabel(this, today);
            event.countdown = "Можно отдыхать";
        } else {
            event.headline = "УРОКИ ЗАКОНЧИЛИСЬ";
            event.title = "Свободное время";
            event.detail = lessons.isEmpty() ? AppStore.getDayModeLabel(this, today) : "Школьная часть дня завершена";
            event.countdown = "Домашние задания или отдых";
        }
        if (event.detail == null || event.detail.isEmpty()) event.detail = "Плановых событий больше нет";
        return event;
    }

    private void buildHome() {
        Calendar now=Calendar.getInstance(); int d=now.get(Calendar.DAY_OF_WEEK);
        int nowSeconds=now.get(Calendar.HOUR_OF_DAY)*3600+now.get(Calendar.MINUTE)*60+now.get(Calendar.SECOND);
        int mins=nowSeconds/60;
        HomeEvent nextEvent=resolveHomeEvent(d,nowSeconds);
        heading("Твой день", ScheduleData.dayName(d) + " · " + new SimpleDateFormat("d MMMM",new Locale("ru", "RU")).format(new Date()));
        LinearLayout hero=card();
        hero.addView(text(nextEvent.headline,10,ACCENT,true));
        gap(hero,8); hero.addView(text(nextEvent.title,25,TEXT,true));
        gap(hero,4); hero.addView(text(nextEvent.detail,13,MUTED,false));
        gap(hero,12); hero.addView(text(nextEvent.countdown,18,TEXT,true));
        boolean schoolOn = AppStore.isSchoolOn(this, now.getTime());
        List<ScheduleData.Lesson> lessons = schoolOn ? ScheduleData.lessons(this,d) : java.util.Collections.emptyList();
        for (ScheduleData.Lesson lesson : lessons) {
            if (lesson.start > mins) {
                if (!nextEvent.upcomingLesson) {
                    gap(hero, 8);
                    hero.addView(text("Следующий урок · " + lesson.subject + " через "
                            + duration(lesson.start - mins), 13, ACCENT, false));
                }
                break;
            }
        }
        content.addView(hero,lp(-1,-2)); gap(content,14);

        LinearLayout tr=card(); tr.addView(text("ТРЕНИРОВКИ",11,ACCENT,true)); gap(tr,7);
        tr.addView(text(trainingLine(new Date(),true),14,TEXT,false));
        tr.addView(text(trainingLine(new Date(),false),14,TEXT,false));
        content.addView(tr,lp(-1,-2)); gap(content,14);

        content.addView(text("РАСПИСАНИЕ СЕГОДНЯ",12,ACCENT,true),lp(-1,28));
        if(!schoolOn) {
            String mode=AppStore.getDayModeLabel(this,new Date());
            content.addView(text(mode.isEmpty()?"Сегодня нет уроков":mode,14,ACCENT,true));
        } else if(lessons.isEmpty()) content.addView(text("Сегодня можно выдохнуть. Уроков нет ✨",14,MUTED,false));
        for(ScheduleData.Lesson l:lessons) addLessonRow(content,l,mins);
        gap(content,12);
        List<AppStore.Homework> tasks=AppStore.getHomework(this); int pending=0; for(AppStore.Homework h:tasks) if(!h.done) pending++;
        LinearLayout hw=card(); hw.addView(text("ДОМАШНИЕ ЗАДАНИЯ",11,ACCENT,true)); gap(hw,5);
        hw.addView(text(pending==0?"Нет активных заданий — красота!":"Осталось заданий: "+pending,18,TEXT,true));
        content.addView(hw,lp(-1,-2));
        android.appwidget.AppWidgetManager widgets = android.appwidget.AppWidgetManager.getInstance(this);
        if (widgets != null && widgets.isRequestPinAppWidgetSupported()) {
            gap(content, 12);
            content.addView(button("Добавить виджет", () -> {
                boolean requested = widgets.requestPinAppWidget(
                        new android.content.ComponentName(this, ScheduleWidgetProvider.class), null, null);
                if (!requested) Toast.makeText(this, "Выбери виджет на главном экране", Toast.LENGTH_LONG).show();
            }), lp(-1, 48));
        }
    }
    private String duration(int mins) {
        mins = Math.max(0, mins);
        return (mins / 60 > 0 ? (mins / 60) + " ч " : "") + (mins % 60) + " мин";
    }

    private int trainingStart(boolean morning,int day) { if(morning) return 7*60; return day==Calendar.FRIDAY?15*60:14*60; }
    private int trainingEnd(boolean morning,int day) { if(morning) return 9*60; return day==Calendar.FRIDAY?18*60:17*60; }
    private String trainingLine(Date date,boolean morning) {
        Calendar c=Calendar.getInstance(); c.setTime(date); int d=c.get(Calendar.DAY_OF_WEEK);
        boolean on=AppStore.isTrainingOn(this,date,morning);
        if(!on) return (morning?"Утренняя":"Вечерняя")+" · нет тренировки";
        return (morning?"Утренняя":"Вечерняя")+" · "+ScheduleData.format(trainingStart(morning,d))+"–"+ScheduleData.format(trainingEnd(morning,d));
    }
    private void addLessonRow(LinearLayout parent, ScheduleData.Lesson l,int now) {
        boolean active=now>=l.start&&now<l.end;
        LinearLayout r=row();
        r.setPadding(dp(12),dp(8),dp(12),dp(8));
        r.setBackground(rounded(active?ACTIVE:ROW, active?Color.argb(65,55,205,105):EDGE));
        TextView time=text(l.time(),11,active?ACCENT:MUTED,true);
        r.addView(time,lp(92,-2));
        TextView subject=text(l.subject,14,TEXT,true);
        r.addView(subject,new LinearLayout.LayoutParams(0,dp(24),1));
        TextView number=text("№"+l.number,10,MUTED,false);
        r.addView(number,lp(26,-2));
        // Long-press is deliberate; an ordinary tap must never alter the official timetable.
        r.setOnLongClickListener(v -> { editLesson(l); return true; });
        parent.addView(r,lp(-1,46));
        gap(parent,5);
    }


    private void editLesson(ScheduleData.Lesson lesson) {
        Calendar c=Calendar.getInstance(); int day=c.get(Calendar.DAY_OF_WEEK);
        if("schedule".equals(page)) day=selectedDay;
        final int selected=day;
        EditText input=new EditText(this); input.setText(lesson.subject); input.setSingleLine(true);
        new android.app.AlertDialog.Builder(this).setTitle("Изменить предмет · урок "+lesson.number).setView(input)
                .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{
                    String value=input.getText().toString().trim();
                    if(value.isEmpty()) return;
                    String[] defaults=ScheduleData.defaultSubjects(selected);
                    AppStore.setSubject(this,selected,lesson.number-1,value,defaults);
                    ScheduleWidgetProvider.refreshAll(this); showPage(page);
                }).show();
    }

    private void buildSchedule() {
        heading("Расписание недели","Первая группа · исходный список предметов");
        LinearLayout days=row(); days.setGravity(Gravity.CENTER);
        for (int d = Calendar.MONDAY; d <= Calendar.SATURDAY + 1; d++) {
            final int day=d > Calendar.SATURDAY ? Calendar.SUNDAY : d; TextView b=text(ScheduleData.shortDayName(day),12,selectedDay==day?ACCENT:MUTED,true); b.setGravity(Gravity.CENTER); b.setBackground(rounded(selectedDay==day?ACTIVE:CARD,selectedDay==day?Color.argb(65,55,205,105):EDGE));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(42),1); p.setMargins(dp(2),0,dp(2),0); days.addView(b,p); b.setOnClickListener(v->{selectedDay=day; showPage("schedule");});
        }
        content.addView(days,lp(-1,45)); gap(content,12);
        content.addView(text(ScheduleData.dayName(selectedDay),20,TEXT,true),lp(-1,34));
        List<ScheduleData.Lesson> ls=ScheduleData.lessons(this,selectedDay);
        for(ScheduleData.Lesson l:ls) addLessonRow(content,l,-1);
        if (ls.isEmpty()) {
            content.addView(text("Выходной · уроков нет", 14, MUTED, false));
        } else {
            if(selectedDay==Calendar.MONDAY) { gap(content,5); content.addView(text("«Культура речи» исключена по твоему уточнению.",11,MUTED,false)); }
            gap(content,7);
            content.addView(text("Удерживай предмет, чтобы изменить его. Восстановление вернёт исходный список.",11,MUTED,false));
            gap(content,7);
            content.addView(button("Вернуть исходные предметы этого дня",()->{
                new android.app.AlertDialog.Builder(this)
                        .setTitle("Восстановить расписание?")
                        .setMessage("Для этого дня будут возвращены предметы из твоего исходного расписания.")
                        .setNegativeButton("Отмена",null)
                        .setPositiveButton("Восстановить",(dialog,which)->{
                            AppStore.resetSubjectsForDay(this,selectedDay);
                            ScheduleWidgetProvider.refreshAll(this);
                            showPage("schedule");
                        }).show();
            }),lp(-1,42));
        }
        gap(content,12);
        LinearLayout note=card(); note.addView(text("СЕТКА ЗВОНКОВ",11,ACCENT,true)); gap(note,5);
        note.addView(text("Первый урок в 09:25. Урок длится 40 минут.",13,MUTED,false));
        gap(note, 8);
        note.addView(button("Перемена · " + AppStore.breakMinutes(this) + " мин", this::editBreak), lp(-1, 46));
        if (AppStore.breakMinutes(this) > 18) {
            note.addView(text("При такой перемене уроки могут пересекаться с тренировкой.", 12, ACCENT, false));
        }
        content.addView(note,lp(-1,-2));
    }

    private void editBreak() {
        android.widget.NumberPicker picker = new android.widget.NumberPicker(this);
        picker.setMinValue(1);
        picker.setMaxValue(60);
        picker.setValue(AppStore.breakMinutes(this));
        new android.app.AlertDialog.Builder(this)
                .setTitle("Перемена в минутах")
                .setView(picker)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    picker.clearFocus();
                    AppStore.setBreakMinutes(this, picker.getValue());
                    ScheduleWidgetProvider.refreshAll(this);
                    showPage("schedule");
                }).show();
    }

    private void buildTraining() {
        heading("Тренировки","Регулярный график + исключения на конкретные даты");
        LinearLayout choose=card(); choose.addView(text("ВЫБРАННАЯ ДАТА",11,ACCENT,true));
        TextView date=text(new SimpleDateFormat("EEEE, d MMMM yyyy",new Locale("ru", "RU")).format(selectedDate.getTime()),17,TEXT,true); date.setPadding(0,dp(8),0,dp(10)); choose.addView(date);
        choose.addView(button("Выбрать дату",()->new DatePickerDialog(this,(v,y,m,day)->{selectedDate.set(y,m,day); showPage("training");},selectedDate.get(Calendar.YEAR),selectedDate.get(Calendar.MONTH),selectedDate.get(Calendar.DAY_OF_MONTH)).show()),lp(-1,45));
        gap(choose,12);
        boolean m=AppStore.isTrainingOn(this,selectedDate.getTime(),true), e=AppStore.isTrainingOn(this,selectedDate.getTime(),false);
        choose.addView(text("Утренняя · 07:00–09:00 · "+(m?"по плану":"отменена"),14,TEXT,true)); gap(choose,5);
        choose.addView(button(m?"Отменить утреннюю":"Вернуть утреннюю",()->{AppStore.setTrainingOn(this,selectedDate.getTime(),true,!m); ScheduleWidgetProvider.refreshAll(this); showPage("training");}),lp(-1,44));
        gap(choose,12);
        Calendar sc=(Calendar)selectedDate.clone(); int d=sc.get(Calendar.DAY_OF_WEEK); String eve=(d==Calendar.FRIDAY?"15:00–18:00":"14:00–17:00");
        choose.addView(text("Вечерняя · "+eve+" · "+(e?"по плану":"нет"),14,TEXT,true)); gap(choose,5);
        choose.addView(button(e?"Отменить вечернюю":"Добавить вечернюю",()->{AppStore.setTrainingOn(this,selectedDate.getTime(),false,!e); ScheduleWidgetProvider.refreshAll(this); showPage("training");}),lp(-1,44));
        gap(choose,10);
        choose.addView(button("Сбросить исключения на эту дату",()->{AppStore.resetTrainingDate(this,selectedDate.getTime()); ScheduleWidgetProvider.refreshAll(this); showPage("training");}),lp(-1,42));
        content.addView(choose,lp(-1,-2)); gap(content,14);
        content.addView(text("БАЗОВАЯ НЕДЕЛЯ",12,ACCENT,true),lp(-1,28));
        String[] lines={"Пн · утро 07–09 · вечер 14–17","Вт · утро 07–09 · вечер 14–17","Ср · утро 07–09 · вечером нет","Чт · утро 07–09 · вечер 14–17","Пт · утро 07–09 · вечер 15–18","Сб · утро 07–09 · вечером нет","Вс · выходной"};
        for(String line:lines) content.addView(text("•  "+line,13,MUTED,false),lp(-1,28));
    }

    private void buildModes() {
        heading("Режимы и исключения", "Отмечай болезнь, каникулы и дни без школы или тренировок");
        LinearLayout dates=card();
        dates.addView(text("ПЕРИОД ДЕЙСТВИЯ",11,ACCENT,true)); gap(dates,6);
        dates.addView(text("С даты: "+new SimpleDateFormat("d MMM yyyy",new Locale("ru", "RU")).format(selectedDate.getTime()),14,TEXT,true));
        dates.addView(button("Выбрать начальную дату",()->new DatePickerDialog(this,(v,y,m,d)->{selectedDate.set(y,m,d); if(selectedEndDate.before(selectedDate)) selectedEndDate.setTime(selectedDate.getTime()); showPage("modes");},selectedDate.get(Calendar.YEAR),selectedDate.get(Calendar.MONTH),selectedDate.get(Calendar.DAY_OF_MONTH)).show()),lp(-1,42));
        gap(dates,7);
        dates.addView(text("По дату: "+new SimpleDateFormat("d MMM yyyy",new Locale("ru", "RU")).format(selectedEndDate.getTime()),14,TEXT,true));
        dates.addView(button("Выбрать конечную дату",()->new DatePickerDialog(this,(v,y,m,d)->{selectedEndDate.set(y,m,d); showPage("modes");},selectedEndDate.get(Calendar.YEAR),selectedEndDate.get(Calendar.MONTH),selectedEndDate.get(Calendar.DAY_OF_MONTH)).show()),lp(-1,42));
        content.addView(dates,lp(-1,-2)); gap(content,12);

        content.addView(text("ГОТОВЫЕ РЕЖИМЫ",12,ACCENT,true),lp(-1,28));
        addModeCard("🤒  Болею", "Школа и обе тренировки отменяются на выбранный период", "sick");
        addModeCard("🌴  Каникулы", "Школы нет, тренировки остаются по обычному графику", "holiday");
        addModeCard("🏫  Нет школы", "Пропуск школы; тренировки не меняются", "no_school");
        addModeCard("🥊  Без тренировок", "Утренняя и вечерняя тренировки отменяются; школа остаётся", "no_training");
        addModeCard("🛌  Полный выходной", "Нет ни школы, ни утренней и вечерней тренировок", "full_break");
        addModeCard("🌅  Без утренней тренировки", "Отменяется только утренняя тренировка", "morning_off");
        addModeCard("🌆  Без вечерней тренировки", "Отменяется только вечерняя тренировка", "evening_off");
        gap(content,8);
        content.addView(button("↩  Вернуть обычный график на период",()->applyModeRange("normal")),lp(-1,46));
        gap(content,10);
        LinearLayout info=card(); info.addView(text("ВАЖНО",11,ACCENT,true)); gap(info,5);
        info.addView(text("Режим применяется только к выбранным датам. Остальная неделя не меняется. Можно выбрать один день или целый период. «Болею» и «Полный выходной» отключают и школу, и обе тренировки.",13,MUTED,false));
        content.addView(info,lp(-1,-2));
    }

    private void addModeCard(String title, String subtitle, String mode) {
        LinearLayout c=card(); c.addView(text(title,16,TEXT,true)); gap(c,3); c.addView(text(subtitle,12,MUTED,false)); gap(c,9);
        c.addView(button("Применить на выбранный период",()->applyModeRange(mode)),lp(-1,42));
        content.addView(c,lp(-1,-2)); gap(content,8);
    }

    private void applyModeRange(String mode) {
        Calendar cursor=(Calendar)selectedDate.clone(); cursor.set(Calendar.HOUR_OF_DAY,12); cursor.set(Calendar.MINUTE,0); cursor.set(Calendar.SECOND,0); cursor.set(Calendar.MILLISECOND,0);
        Calendar end=(Calendar)selectedEndDate.clone(); end.set(Calendar.HOUR_OF_DAY,12); end.set(Calendar.MINUTE,0); end.set(Calendar.SECOND,0); end.set(Calendar.MILLISECOND,0);
        if(end.before(cursor)) { Toast.makeText(this,"Конечная дата раньше начальной",Toast.LENGTH_LONG).show(); return; }
        int count = 0;
        Calendar date = (Calendar) cursor.clone();
        while (!date.after(end)) {
            if (++count > 366) {
                Toast.makeText(this, "Выбери не больше 366 дней за раз", Toast.LENGTH_LONG).show();
                return;
            }
            date.add(Calendar.DATE, 1);
        }
        AppStore.setDayModeRange(this, cursor.getTime(), end.getTime(), mode);
        ScheduleWidgetProvider.refreshAll(this);
        Toast.makeText(this, mode.equals("normal")?"Обычный график восстановлен на "+count+" дн.":"Режим применён на "+count+" дн.",Toast.LENGTH_LONG).show();
        showPage("modes");
    }

    private void buildHomework() {
        heading("Домашние задания","Добавляй предмет, описание и срок сдачи");
        content.addView(button("＋  Добавить задание",this::showAddHomeworkDialog),lp(-1,48)); gap(content,12);
        List<AppStore.Homework> tasks=AppStore.getHomework(this);
        if(tasks.isEmpty()) content.addView(text("Пока заданий нет. Добавь первое — здесь появятся сроки и напоминания.",14,MUTED,false));
        for(AppStore.Homework h:tasks) {
            LinearLayout c=card(); LinearLayout r=row();
            CheckBox done=new CheckBox(this); done.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT)); done.setChecked(h.done); done.setOnClickListener(v->{AppStore.toggleHomework(this,h.id); for(AppStore.Homework updated:AppStore.getHomework(this)) if(updated.id.equals(h.id)) { if(updated.done) cancelReminder(updated); else scheduleReminder(updated); break; } showPage("homework");}); r.addView(done,lp(38,42));
            LinearLayout info=column(); info.addView(text(h.subject,16,TEXT,true)); info.addView(text(h.description,13,MUTED,false));
            info.addView(text("Сдать: "+new SimpleDateFormat("EEE, d MMM · HH:mm",new Locale("ru", "RU")).format(new Date(h.dueAt)),11,ACCENT,false));
            r.addView(info,new LinearLayout.LayoutParams(0,-2,1)); c.addView(r);
            if(h.done) c.setAlpha(0.55f);
            c.setOnLongClickListener(v->{new android.app.AlertDialog.Builder(this).setTitle("Удалить задание?").setMessage(h.subject).setNegativeButton("Отмена",null).setPositiveButton("Удалить",(a,b)->{AppStore.deleteHomework(this,h.id); cancelReminder(h); showPage("homework");}).show(); return true;});
            content.addView(c,lp(-1,-2)); gap(content,8);
        }
        content.addView(text("Подсказка: нажми на галочку, чтобы отметить выполнение. Удерживай карточку, чтобы удалить задание.",11,MUTED,false));
    }

    private void showAddHomeworkDialog() {
        LinearLayout form=column(); form.setPadding(dp(8),dp(5),dp(8),dp(2));
        EditText subject=new EditText(this); subject.setSingleLine(true); subject.setHint("Предмет, например: Алгебра"); form.addView(subject,lp(-1,52));
        EditText description=new EditText(this); description.setHint("Что задали?"); description.setMinLines(2); description.setGravity(Gravity.TOP); form.addView(description,lp(-1,90));
        Calendar due=Calendar.getInstance(); due.add(Calendar.DAY_OF_MONTH,1); due.set(Calendar.HOUR_OF_DAY,20); due.set(Calendar.MINUTE,0); due.set(Calendar.SECOND,0); due.set(Calendar.MILLISECOND,0);
        TextView dueText=text("Сдать: "+new SimpleDateFormat("d MMM yyyy · HH:mm",new Locale("ru", "RU")).format(due.getTime()),13,ACCENT,true); form.addView(dueText,lp(-1,40));
        form.addView(button("Изменить срок сдачи",()->{
            new DatePickerDialog(this,(v,y,m,d)->{due.set(y,m,d); new TimePickerDialog(this,(tv,h,min)->{due.set(Calendar.HOUR_OF_DAY,h); due.set(Calendar.MINUTE,min); dueText.setText("Сдать: "+new SimpleDateFormat("d MMM yyyy · HH:mm",new Locale("ru", "RU")).format(due.getTime()));},due.get(Calendar.HOUR_OF_DAY),due.get(Calendar.MINUTE),true).show();},due.get(Calendar.YEAR),due.get(Calendar.MONTH),due.get(Calendar.DAY_OF_MONTH)).show();
        }),lp(-1,42));
        new android.app.AlertDialog.Builder(this).setTitle("Новое домашнее задание").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(dialog,which)->{
            String s=subject.getText().toString().trim(); String desc=description.getText().toString().trim();
            if(s.isEmpty()){Toast.makeText(this,"Укажи предмет",Toast.LENGTH_SHORT).show();return;}
            String id=UUID.randomUUID().toString(); AppStore.Homework h=new AppStore.Homework(id,s,desc,due.getTimeInMillis(),false); AppStore.addHomework(this,h); scheduleReminder(h); showPage("homework");
        }).show();
    }

    private void scheduleReminder(AppStore.Homework h) {
        long now = System.currentTimeMillis();
        if (h.dueAt <= now) return;
        long at = Math.max(Math.min(now + 60000L, h.dueAt), h.dueAt - 7200000L);
        Intent i=new Intent(this,HomeworkReminderReceiver.class); i.putExtra("title",h.subject); i.putExtra("description",h.description); i.putExtra("id",h.id);
        int request=h.id.hashCode(); PendingIntent pi=PendingIntent.getBroadcast(this,request,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi); } catch(Exception ex) { am.set(AlarmManager.RTC_WAKEUP,at,pi); }
        boolean enabled = getSystemService(NotificationManager.class).areNotificationsEnabled();
        Toast.makeText(this, enabled ? "Напоминание запланировано" : "Уведомления отключены в настройках", Toast.LENGTH_SHORT).show();
    }

    private void cancelReminder(AppStore.Homework h) {
        Intent i=new Intent(this,HomeworkReminderReceiver.class);
        PendingIntent pi=PendingIntent.getBroadcast(this,h.id.hashCode(),i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(pi!=null) { ((AlarmManager)getSystemService(ALARM_SERVICE)).cancel(pi); pi.cancel(); }
    }

    private void createNotificationChannel() {
        if(Build.VERSION.SDK_INT>=26) {
            NotificationChannel ch=new NotificationChannel("homework", "Домашние задания", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Напоминания о сроках сдачи домашних заданий");
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }
}
