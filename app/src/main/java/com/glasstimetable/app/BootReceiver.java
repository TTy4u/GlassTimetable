package com.glasstimetable.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.List;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        ScheduleWidgetProvider.refreshAll(context);
        List<AppStore.Homework> tasks=AppStore.getHomework(context);
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        for(AppStore.Homework h:tasks) {
            if(h.done) continue;
            long at=h.dueAt-2*60*60*1000L;
            if(at<=System.currentTimeMillis()) continue;
            Intent i=new Intent(context,HomeworkReminderReceiver.class); i.putExtra("title",h.subject); i.putExtra("description",h.description); i.putExtra("id",h.id);
            PendingIntent pi=PendingIntent.getBroadcast(context,h.id.hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi); } catch(Exception ex) { am.set(AlarmManager.RTC_WAKEUP,at,pi); }
        }
    }
}
