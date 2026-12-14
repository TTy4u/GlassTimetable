package com.glasstimetable.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class HomeworkReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!context.getSystemService(NotificationManager.class).areNotificationsEnabled()) return;
        String title=intent.getStringExtra("title");
        String description=intent.getStringExtra("description");
        String id=intent.getStringExtra("id");
        if(title==null) title="Домашнее задание";
        if(id!=null) {
            boolean active=false;
            for(AppStore.Homework h:AppStore.getHomework(context)) if(h.id.equals(id) && !h.done) { active=true; break; }
            if(!active) return;
        }
        Intent open=new Intent(context,MainActivity.class);
        PendingIntent content=PendingIntent.getActivity(context, id==null?0:id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26) b=new Notification.Builder(context,"homework"); else b=new Notification.Builder(context);
        b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Скоро срок сдачи: "+title)
                .setContentText(description==null||description.isEmpty()?"Проверь домашнее задание":"Проверь: "+description)
                .setStyle(new Notification.BigTextStyle().bigText(description==null?"Проверь домашнее задание":description))
                .setAutoCancel(true).setContentIntent(content);
        ((NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id==null?title.hashCode():id.hashCode(),b.build());
    }
}
