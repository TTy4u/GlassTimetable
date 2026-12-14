package com.glasstimetable.app;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import java.util.Calendar;
import java.util.List;
import static java.util.Calendar.*;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 35})
public class InflateTest {
    private void inflate(int layout) {
        Context context = RuntimeEnvironment.getApplication();
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);
        assertNotNull(views.apply(context, new FrameLayout(context)).findViewById(R.id.widget_title));
    }

    @Test public void compact() { inflate(R.layout.schedule_widget_compact); }
    @Test public void wide() { inflate(R.layout.schedule_widget); }

    private final Context context = RuntimeEnvironment.getApplication();

    private Calendar at(int date, int hour, int minute) {
        Calendar now = Calendar.getInstance();
        now.clear();
        now.set(2026, DECEMBER, date, hour, minute);
        return now;
    }

    private View render(Calendar now, boolean wide) {
        RemoteViews views = ScheduleWidgetProvider.render(context, now, wide ? ScheduleWidgetProvider.Size.WIDE : ScheduleWidgetProvider.Size.SMALL, 24);
        View root = views.apply(context, new FrameLayout(context));
        views.reapply(context, root);
        assertTrue(root.hasOnClickListeners());
        return root;
    }

    private String text(View root, int id) {
        return ((TextView)root.findViewById(id)).getText().toString();
    }

    @Test public void initialLayout() {
        RemoteViews initial = new RemoteViews(context.getPackageName(), R.layout.widget_initial);
        assertEquals(R.id.widget_root, initial.apply(context, new FrameLayout(context)).getId());
    }

    @Test public void checkWholeWeekAndBothSizes() {
        int[] count = {5,5,5,5,6,3,0};
        boolean[] evening = {true,true,false,true,true,false,false};
        for (int i = 0; i < 7; i++) {
            Calendar now = at(14 + i, 9, 25);
            int day = now.get(DAY_OF_WEEK);
            assertEquals(i < 6, AppStore.isTrainingOn(context, now.getTime(), true));
            assertEquals(evening[i], AppStore.isTrainingOn(context, now.getTime(), false));
            List<ScheduleData.Lesson> lessons = ScheduleData.lessons(context, day);
            assertEquals(count[i], lessons.size());
            for (boolean wide : new boolean[]{true, false}) {
                View root = render(now, wide);
                assertEquals(i == 6 ? "День отдыха" : lessons.get(0).subject.replace(" · 1 группа", ""),
                        text(root, R.id.widget_title));
                assertEquals(i == 6 ? View.GONE : View.VISIBLE, root.findViewById(R.id.widget_countdown).getVisibility());
                if (wide) assertEquals(i == 4 ? View.VISIBLE : View.GONE,
                        root.findViewById(R.id.widget_lesson_row_6).getVisibility());
            }
        }
    }

    @Test public void mondayAndFridayTransitions() {
        assertEquals("Утренняя тренировка", text(render(at(14,7,0),true), R.id.widget_title));
        assertEquals("История", text(render(at(14,9,0),true), R.id.widget_title));
        assertEquals("Русский язык", text(render(at(14,10,5),true), R.id.widget_title));
        View friday = render(at(18,14,39),true);
        assertEquals("Общество", text(friday, R.id.widget_lesson_subject_6));
        assertEquals("Общество", text(friday, R.id.widget_title));
        assertEquals("Вечерняя тренировка", text(render(at(18,14,40),true), R.id.widget_title));
        assertEquals("15:00–18:00", text(render(at(18,15,0),false), R.id.widget_subtitle));
        assertEquals("Свободное время", text(render(at(18,18,0),false), R.id.widget_title));
    }

    @Test public void breakLengthAndSubjectEditing() {
        AppStore.ensureCanonicalSchedule(context);
        AppStore.setBreakMinutes(context, 10);
        AppStore.setSubject(context, MONDAY, 0, "Физика", ScheduleData.defaultSubjects(MONDAY));
        assertEquals("Физика", text(render(at(14,9,26),true), R.id.widget_title));
        assertEquals("Русский язык", ScheduleData.lessons(context,TUESDAY).get(0).subject);
        assertEquals("10:15–10:55", ScheduleData.lessons(context,MONDAY).get(1).time());
        AppStore.resetSubjectsForDay(context,MONDAY);
        assertEquals("История", ScheduleData.lessons(context,MONDAY).get(0).subject);
    }

    @Test public void rangeAndHomeworkSurviveScheduleMigration() {
        Calendar first = at(14,9,30);
        Calendar last = at(15,9,30);
        AppStore.addHomework(context, new AppStore.Homework("1","История","",last.getTimeInMillis(),false));
        AppStore.setDayModeRange(context, first.getTime(), last.getTime(), "sick");
        assertEquals("Свободный день", text(render(first,true), R.id.widget_title));
        assertFalse(AppStore.isSchoolOn(context,last.getTime()));
        assertTrue(AppStore.isSchoolOn(context,at(16,9,30).getTime()));
        AppStore.setDayMode(context, first.getTime(), "holiday");
        assertTrue(AppStore.isTrainingOn(context,first.getTime(),false));
        assertFalse(AppStore.isSchoolOn(context,first.getTime()));
        AppStore.toggleHomework(context, "1");
        assertTrue(AppStore.getHomework(context).get(0).done);
        AppStore.deleteHomework(context, "1");
        assertTrue(AppStore.getHomework(context).isEmpty());
    }

    @Test public void hostReceivesClickableWidget() {
        RemoteViews host = ScheduleWidgetProvider.forHost(context, at(14,9,25), new android.os.Bundle(), 10);
        View view = host.apply(context, new FrameLayout(context));
        assertTrue(view.hasOnClickListeners());
        assertEquals("История", text(view, R.id.widget_title));
    }

    @Test public void homeworkNotificationOnlyForActiveTask() {
        android.app.NotificationManager manager = context.getSystemService(android.app.NotificationManager.class);
        manager.createNotificationChannel(new android.app.NotificationChannel(
                "homework", "Домашние задания", android.app.NotificationManager.IMPORTANCE_DEFAULT));
        String id = "task";
        AppStore.addHomework(context, new AppStore.Homework(id,"История","",System.currentTimeMillis()+7200000L,false));
        android.content.Intent reminder = new android.content.Intent(context, HomeworkReminderReceiver.class)
                .putExtra("id", id).putExtra("title", "История");
        HomeworkReminderReceiver receiver = new HomeworkReminderReceiver();
        receiver.onReceive(context, reminder);
        assertEquals(1, manager.getActiveNotifications().length);
        manager.cancelAll();
        AppStore.toggleHomework(context, id);
        receiver.onReceive(context, reminder);
        assertEquals(0, manager.getActiveNotifications().length);
    }

    @Test public void allSubjectsHaveDistinctIcons() {
        java.util.Set<Integer> icons = new java.util.HashSet<>();
        for (int day = MONDAY; day <= SATURDAY; day++) {
            for (String subject : ScheduleData.defaultSubjects(day)) {
                int icon = ScheduleWidgetProvider.subjectIcon(subject);
                assertNotEquals(R.drawable.ic_widget_lesson, icon);
                assertNotNull(context.getDrawable(icon));
                icons.add(icon);
            }
        }
        assertEquals(14, icons.size());
        assertEquals(R.drawable.ic_widget_history, ScheduleWidgetProvider.subjectIcon("История"));
        assertEquals(R.drawable.ic_widget_chemistry, ScheduleWidgetProvider.subjectIcon("Химия"));
        assertEquals(R.drawable.ic_widget_lesson, ScheduleWidgetProvider.subjectIcon("Свой предмет"));
    }

    @Test public void iconChangesOnSameWidgetAndRowsResetOnSunday() {
        for (ScheduleWidgetProvider.Size size : ScheduleWidgetProvider.Size.values()) {
            RemoteViews first = ScheduleWidgetProvider.render(context, at(14,9,30), size, 12);
            View root = first.apply(context, new FrameLayout(context));
            android.widget.ImageView icon = root.findViewById(R.id.widget_icon);
            assertNotNull(icon.getDrawable());
            android.graphics.drawable.Drawable book = icon.getDrawable();
            ScheduleWidgetProvider.render(context, at(14,13,10), size, 12).reapply(context, root);
            assertEquals("Химия", text(root, R.id.widget_title));
            assertNotSame(book, icon.getDrawable());
            ScheduleWidgetProvider.render(context, at(20,13,10), size, 12).reapply(context, root);
            assertEquals("День отдыха", text(root, R.id.widget_title));
            if (root.findViewById(R.id.widget_lesson_list) != null) {
                assertEquals(View.GONE, root.findViewById(R.id.widget_lesson_list).getVisibility());
                assertEquals(View.VISIBLE, root.findViewById(R.id.widget_empty).getVisibility());
            }
        }
    }
}
